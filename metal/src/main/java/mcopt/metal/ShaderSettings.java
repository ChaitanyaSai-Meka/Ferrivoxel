package mcopt.metal;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/** File values and launcher overrides share the same defaults as startup. */
public final class ShaderSettings {
	public static final String SHADER = "shader", PRESET = "shader.preset";
	private static final String PREFIX = "mcopt.own.";
	private static final String[] KEYS = { SHADER, PRESET, "shadows", "shadowRes", "shadowRange", "entityShadows",
		"ssr", "post", "clouds", "bloom", "godrays", "waving", "wetness", "ssao", "glowingOres" };
	private static final Map<String, String> jvm = new LinkedHashMap<>();
	private static String untouchedFirstLaunchConfig;

	private ShaderSettings() {}

	static void captureJvm(Properties flags) {
		for (String key : KEYS) {
			String value = flags.getProperty(PREFIX + key);
			if (value != null) jvm.put(key, value);
		}
	}

	static void recordFirstLaunchConfig(String contents) {
		untouchedFirstLaunchConfig = contents;
	}

	public static String override(String key) {
		return jvm.get(key);
	}

	public static Map<String, String> current() {
		Map<String, String> values = new LinkedHashMap<>();
		for (String key : KEYS) {
			String value = System.getProperty(PREFIX + key);
			if (value != null) values.put(key, value);
		}
		return resolve(values);
	}

	public static Map<String, String> defaults(String preset) {
		return resolve(Map.of(PRESET, preset));
	}

	private static Map<String, String> resolve(Map<String, String> requested) {
		Properties flags = new Properties();
		requested.forEach((key, value) -> flags.setProperty(PREFIX + key, value));
		jvm.forEach((key, value) -> flags.setProperty(PREFIX + key, value));
		boolean enabled = Boolean.parseBoolean(flags.getProperty(PREFIX + SHADER));
		// Show usable preset defaults even when the shader is off.
		flags.setProperty(PREFIX + SHADER, "true");
		ShaderPreset.apply(flags);
		flags.setProperty(PREFIX + SHADER, Boolean.toString(enabled));
		Map<String, String> resolved = new LinkedHashMap<>();
		for (String key : KEYS) {
			String value = flags.getProperty(PREFIX + key);
			switch (key) {
				case PRESET -> {}
				case "shadowRes" -> value = Integer.toString(Integer.highestOneBit(Math.clamp(integer(value, 1024), 512, 2048)));
				case "shadowRange" -> value = Integer.toString(Math.clamp(integer(value, 64), 32, 160));
				default -> value = Boolean.toString(Boolean.parseBoolean(value));
			}
			resolved.put(key, value);
		}
		return resolved;
	}

	private static int integer(String value, int fallback) {
		try {
			return Integer.decode(value);
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	public static void install(Map<String, String> settings) {
		settings.forEach((key, value) -> {
			if (override(key) == null) System.setProperty(PREFIX + key, value);
		});
	}

	public static void save(Path file, Map<String, String> original, Map<String, String> settings) throws IOException {
		Map<String, String> changes = new LinkedHashMap<>();
		boolean presetChanged = !settings.get(PRESET).equals(original.get(PRESET));
		boolean fresh = !Files.exists(file);
		for (String key : KEYS) {
			if (override(key) == null && (fresh || (presetChanged && !key.equals(SHADER))
				|| !settings.get(key).equals(original.get(key)))) {
				changes.put(PREFIX + key, settings.get(key));
			}
		}
		if (changes.isEmpty()) return;
		String source = fresh ? "profile=m3-balanced\n" : Files.readString(file, StandardCharsets.UTF_8);
		// Profile writes a starter file before the options menu exists. Treat that
		// untouched implicit profile like a missing file on first shader enable.
		if (!fresh && Boolean.parseBoolean(settings.get(SHADER)) && source.equals(untouchedFirstLaunchConfig)) {
			changes.put("profile", "m3-balanced");
		}
		String updated = rewrite(source, changes);
		Files.createDirectories(file.getParent());
		Path temp = Files.createTempFile(file.getParent(), "ferrivoxel-", ".tmp");
		try {
			Files.writeString(temp, updated, StandardCharsets.UTF_8);
			Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			untouchedFirstLaunchConfig = null;
		} finally {
			Files.deleteIfExists(temp);
		}
	}

	/** Preserve every unrelated logical line, including comments, continuations and original line endings. */
	static String rewrite(String source, Map<String, String> changes) throws IOException {
		String newline = source.contains("\r\n") ? "\r\n" : source.contains("\n") ? "\n" : source.contains("\r") ? "\r" : "\n";
		StringBuilder output = new StringBuilder();
		StringBuilder logical = new StringBuilder();
		Map<String, String> remaining = new LinkedHashMap<>(changes);
		for (String line : source.split("(?<=\\n)|(?<=\\r)(?!\\n)")) {
			boolean first = logical.isEmpty();
			logical.append(line);
			String content = line.replaceFirst("[\\r\\n]+$", "");
			String stripped = content.stripLeading();
			boolean comment = first && (stripped.startsWith("#") || stripped.startsWith("!"));
			int end = content.length();
			while (end > 0 && content.charAt(end - 1) == '\\') --end;
			if (!comment && ((content.length() - end) & 1) != 0) continue;
			Properties entry = new Properties();
			entry.load(new StringReader(logical.toString()));
			String key = entry.stringPropertyNames().stream().findFirst().orElse("");
			if (!changes.containsKey(key)) {
				output.append(logical);
			} else if (remaining.containsKey(key)) {
				output.append(key).append('=').append(remaining.remove(key)).append(newline);
			}
			logical.setLength(0);
		}
		// A final orphan continuation must not consume the new keys.
		if (!logical.isEmpty()) output.append(logical).append(newline).append(newline);
		if (!remaining.isEmpty() && !output.isEmpty() && output.charAt(output.length() - 1) != '\n'
			&& output.charAt(output.length() - 1) != '\r') output.append(newline);
		remaining.forEach((key, value) -> output.append(key).append('=').append(value).append(newline));
		return output.toString();
	}
}
