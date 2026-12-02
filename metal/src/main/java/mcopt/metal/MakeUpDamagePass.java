package mcopt.metal;

import com.mojang.renderpearl.api.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipInputStream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;

/** GLSL 120 bindings for the single-target MakeUp 9.6 block damage program. */
public record MakeUpDamagePass(String vertex, String fragment) {
	public static final String FILE = "MakeUp-UltraFast-9.6.zip";
	private static final String HASH = "fa7af14ac14bd77bc1c5d8abf5243e9f3dae08777272790de62b9f388db2f5383f8b00c61da358a356a43635afb7cab80ea7196ffd3a97e22d3184b76e9f3fd3";
	private static final Pattern INCLUDE = Pattern.compile("(?m)^\\h*#include \"/([^\"]+)\"\\h*$");
	private static final Pattern OPTION = Pattern.compile("(?m)^\\h*(?://\\h*)?#define (\\w+)[^\\r\\n]*$");

	private static class Configured {
		static final MakeUpDamagePass PASS = loadConfigured();
	}

	private static MakeUpDamagePass loadConfigured() {
		Path path = FabricLoader.getInstance().getGameDir().resolve("shaderpacks").resolve(FILE);
		try {
			MakeUpDamagePass pass = load(path);
			System.out.println("[Ferrivoxel] Loaded MakeUp 9.6 Low gbuffers_damagedblock for minecraft:pipeline/crumbling");
			return pass;
		} catch (IOException e) {
			System.err.println("[Ferrivoxel] Using stock crumbling shader: " + path + ": " + e.getMessage());
			return null;
		}
	}

	public static ShaderSource bind(ShaderSource stock) {
		var pass = Configured.PASS;
		if (pass == null) return stock;
		return new ShaderSource() {
			public String getShader(Identifier id, ShaderType type) {
				return switch (type) {
					case VERTEX -> pass.vertex;
					case FRAGMENT -> pass.fragment;
					default -> stock.getShader(id, type);
				};
			}
			public CachedIncludeSource getInclude(Identifier id) { return stock.getInclude(id); }
			public void close() { } // The shader manager owns the shared include source.
		};
	}

	static MakeUpDamagePass load(Path file) throws IOException {
		byte[] archive;
		try (var in = Files.newInputStream(file)) {
			archive = in.readNBytes(406831);
		}
		try {
			if (!HexFormat.of().formatHex(MessageDigest.getInstance("SHA-512").digest(archive)).equals(HASH))
				throw new IOException("expected the official 9.6 release ZIP");
		} catch (NoSuchAlgorithmException e) {
			throw new AssertionError(e);
		}
		Map<String, String> files = new HashMap<>();
		try (var zip = new ZipInputStream(new java.io.ByteArrayInputStream(archive))) {
			for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
				String name = entry.getName();
				if (name.startsWith("shaders/") && (name.endsWith(".glsl") || name.endsWith(".properties")
						|| name.startsWith("shaders/world0/gbuffers_damagedblock.")))
					files.put(name.substring(8), new String(zip.readAllBytes(), StandardCharsets.UTF_8));
			}
		}
		Properties settings = new Properties();
		settings.load(new StringReader(files.get("shaders.properties")));
		Map<String, String> low = new HashMap<>();
		for (String token : settings.getProperty("profile.low").trim().split("\\s+")) {
			String[] pair = token.split("=", 2);
			boolean off = token.startsWith("!");
			String key = off ? token.substring(1) : pair[0];
			low.put(key, off ? "" : "#define " + key + (pair.length == 2 ? " " + pair[1] : ""));
		}
		files.compute("lib/config.glsl", (k, config) -> OPTION.matcher(config)
			.replaceAll(m -> Matcher.quoteReplacement(low.getOrDefault(m.group(1), m.group()))));

		String vs = source(files, "vsh")
			.replace("uniform mat4 gbufferProjectionInverse;", "")
			.replace("gbufferProjectionInverse", "inverse(ProjMat)")
			.replace("uniform vec2 taaOffset;", "").replace("uniform vec2 fixedTaaCorrection;", "")
			.replace("varying vec2 texcoord;", "layout(location=0) out vec2 texcoord;")
			.replace("gl_TextureMatrix[0]", "TextureMat").replace("gl_MultiTexCoord0", "vec4(UV0, 0.0, 1.0)")
			.replace("gl_ModelViewProjectionMatrix", "(ProjMat * ModelViewMat)").replace("gl_Vertex", "vec4(Position, 1.0)")
			.replace("gl_FogFragCoord =", "float unusedFogDistance =");
		String fs = source(files, "fsh")
			.replace("uniform sampler2D tex;", "uniform sampler2D Sampler0;")
			.replace("varying vec2 texcoord;", "layout(location=0) in vec2 texcoord;")
			.replace("texture2D(tex,", "texture(Sampler0,")
			.replace("gl_FragData[0]", "fragColor").replace("void main()", "void packMain()");
		String header = "#version 330\n#extension GL_ARB_separate_shader_objects : require\n#define MC_VERSION 260300\n";
		return new MakeUpDamagePass(header + """
			#include <minecraft:dynamictransforms.glsl>
			#include <minecraft:projection.glsl>
			layout(location=0) in vec3 Position;
			layout(location=2) in vec2 UV0;
			""" + vs, header + "layout(location=0) out vec4 fragColor;\n" + fs
			+ "\nvoid main() { packMain(); if (fragColor.a < 0.1) discard; }\n");
	}

	private static String source(Map<String, String> files, String extension) {
		return expand(files, "world0/gbuffers_damagedblock." + extension)
			.replace("#version 120", "").replace("#extension GL_ARB_shader_texture_lod : enable", "");
	}

	private static String expand(Map<String, String> files, String name) {
		return INCLUDE.matcher(files.get(name)).replaceAll(m -> Matcher.quoteReplacement(expand(files, m.group(1))));
	}
}
