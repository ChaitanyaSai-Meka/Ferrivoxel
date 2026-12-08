package mcopt.metal;

import java.util.Locale;
import java.util.Properties;

/** Shader defaults, applied after JVM flags, the instance config and the performance profile. */
enum ShaderPreset {
	FAST(512, 48, false),
	BALANCED(1024, 64, true),
	ULTRA(2048, 96, true);

	private static final String PREFIX = "mcopt.own.";
	private final int shadowRes;
	private final int shadowRange;
	private final boolean costlyEffects;

	ShaderPreset(int shadowRes, int shadowRange, boolean costlyEffects) {
		this.shadowRes = shadowRes;
		this.shadowRange = shadowRange;
		this.costlyEffects = costlyEffects;
	}

	String id() {
		return this.name().toLowerCase(Locale.ROOT);
	}

	static ShaderPreset apply(Properties flags) {
		if (!Boolean.parseBoolean(flags.getProperty(PREFIX + "shader"))) return null;
		String key = PREFIX + "shader.preset";
		String value = flags.getProperty(key, "balanced").trim().toLowerCase(Locale.ROOT);
		ShaderPreset preset = switch (value) {
			case "fast" -> FAST;
			case "ultra" -> ULTRA;
			case "", "balanced" -> BALANCED;
			default -> {
				System.out.println("[Ferrivoxel] Unknown shader preset '" + value + "'. Using balanced.");
				yield BALANCED;
			}
		};
		flags.setProperty(key, preset.id());
		flags.putIfAbsent(PREFIX + "shadowRes", Integer.toString(preset.shadowRes));
		flags.putIfAbsent(PREFIX + "shadowRange", Integer.toString(preset.shadowRange));
		String enabled = Boolean.toString(preset.costlyEffects);
		for (String effect : new String[]{"ssr", "godrays", "entityShadows", "ssao", "glowingOres"}) flags.putIfAbsent(PREFIX + effect, enabled);
		for (String effect : new String[]{"shadows", "post", "clouds", "bloom", "waving", "wetness"}) flags.putIfAbsent(PREFIX + effect, "true");
		return preset;
	}
}
