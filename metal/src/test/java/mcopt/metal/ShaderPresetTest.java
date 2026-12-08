package mcopt.metal;

import java.io.StringReader;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

public final class ShaderPresetTest {
	private static final String PREFIX = "mcopt.own.";

	public static void main(String[] args) throws Exception {
		verify("fast", ShaderPreset.FAST, "512", "48", "false");
		verify(null, ShaderPreset.BALANCED, "1024", "64", "true");
		verify("balanced", ShaderPreset.BALANCED, "1024", "64", "true");
		verify("ultra", ShaderPreset.ULTRA, "2048", "96", "true");
		Properties flags = flags("fast");
		flags.setProperty(PREFIX + "shadowRes", "2048");
		flags.setProperty(PREFIX + "ssr", "true");
		flags.setProperty(PREFIX + "clouds", "false");
		ShaderPreset.apply(flags);
		expect(flags, "shadowRes", "2048");
		expect(flags, "ssr", "true");
		expect(flags, "clouds", "false");
		Properties disabled = new Properties();
		disabled.setProperty(PREFIX + "shader.preset", "ultra");
		if (ShaderPreset.apply(disabled) != null || disabled.size() != 1) throw new AssertionError("shader-off preset mutated properties");
		verifyConfig();
		System.out.println("PASS: native shader presets, launcher overrides, shader-off defaults and config preservation");
	}

	private static void verifyConfig() throws Exception {
		var launcher = new Properties();
		launcher.setProperty(PREFIX + "ssr", "true");
		ShaderSettings.captureJvm(launcher);
		var fast = ShaderSettings.defaults("fast");
		if (!"true".equals(fast.get("ssr")) || !"512".equals(fast.get("shadowRes"))) throw new AssertionError(fast);
		var next = new LinkedHashMap<>(fast);
		next.put("shader", "true");
		var directory = Files.createTempDirectory("ferrivoxel-settings-test");
		var file = directory.resolve("ferrivoxel.properties");
		try {
			ShaderSettings.save(file, fast, next);
			var fresh = new Properties();
			fresh.load(new StringReader(Files.readString(file)));
			if (!"m3-balanced".equals(fresh.getProperty("profile"))) throw new AssertionError(fresh);
			expect(fresh, "shader", "true");
			expect(fresh, "shadowRes", "512");
			if (fresh.containsKey(PREFIX + "ssr")) throw new AssertionError("saved a JVM-locked flag");
			String unrelated = "# untouched comment with slash \\\r\nprofile: m3-balanced\r\n"
				+ "diagnostic = left\\\r\n  right\r\n";
			String input = unrelated + "mcopt.own.shader : fal\\\r\n  se\r\n"
				+ "# mcopt.own.shader=false\r\nmcopt.own.shader=false";
			String output = ShaderSettings.rewrite(input, Map.of(PREFIX + "shader", "true"));
			if (!output.equals(unrelated + "mcopt.own.shader=true\r\n# mcopt.own.shader=false\r\n")) {
				throw new AssertionError(output);
			}
			String generated = "# first launch\nprofile=indie\n";
			ShaderSettings.recordFirstLaunchConfig(generated);
			Files.writeString(file, generated);
			ShaderSettings.save(file, fast, next);
			if (!Files.readString(file).startsWith("# first launch\nprofile=m3-balanced\n")) throw new AssertionError("starter profile not selected");
		} finally {
			Files.deleteIfExists(file);
			Files.delete(directory);
		}
	}

	private static void verify(String name, ShaderPreset expected, String res, String range, String costly) {
		Properties flags = flags(name);
		if (ShaderPreset.apply(flags) != expected) throw new AssertionError("wrong preset for " + name);
		expect(flags, "shader.preset", expected.id());
		expect(flags, "shadowRes", res);
		expect(flags, "shadowRange", range);
		for (String effect : new String[]{"ssr", "godrays", "entityShadows", "ssao", "glowingOres"}) expect(flags, effect, costly);
		for (String effect : new String[]{"shadows", "post", "clouds", "bloom", "waving", "wetness"}) expect(flags, effect, "true");
	}

	private static Properties flags(String name) {
		Properties flags = new Properties();
		flags.setProperty(PREFIX + "shader", "true");
		if (name != null) flags.setProperty(PREFIX + "shader.preset", name);
		return flags;
	}

	private static void expect(Properties flags, String key, String expected) {
		String actual = flags.getProperty(PREFIX + key);
		if (!expected.equals(actual)) throw new AssertionError(key + ": expected " + expected + ", got " + actual);
	}
}
