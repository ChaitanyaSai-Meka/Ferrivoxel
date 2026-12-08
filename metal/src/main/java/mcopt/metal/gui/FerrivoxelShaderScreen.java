package mcopt.metal.gui;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mcopt.metal.ShaderSettings;
import mcopt.metal.own.OwnTerrain;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import static mcopt.metal.ShaderSettings.PRESET;
import static mcopt.metal.ShaderSettings.SHADER;

public final class FerrivoxelShaderScreen extends OptionsSubScreen {
	public static final Component ENTRY_LABEL = Component.literal("Ferrivoxel Shaders…");
	private static final Component TITLE = Component.literal("Ferrivoxel Shaders");
	private static final Component OIT_WARNING = Component.literal(
		"Turn Improved Transparency OFF in Video Settings for native water and SSR.").withStyle(ChatFormatting.GOLD);
	private static final Component RESTART_NOTE = Component.literal(
		"Restart required with the Ferrivoxel terrain renderer and Metal enabled.").withStyle(ChatFormatting.GOLD);
	private final Map<String, String> original = ShaderSettings.current();
	private final Map<String, String> draft = new LinkedHashMap<>(this.original);
	private final Map<String, CycleButton<String>> buttons = new LinkedHashMap<>();
	private MultiLineTextWidget notice;
	private Component error = CommonComponents.EMPTY;
	private boolean reloadAvailable;

	public FerrivoxelShaderScreen(Screen parent, Options options) {
		super(parent, options, TITLE);
	}

	@Override
	protected void addTitle() {
		this.reloadAvailable = OwnTerrain.shaderReloadAvailable();
		this.layout.setHeaderHeight(49);
		LinearLayout header = LinearLayout.vertical().spacing(4);
		header.defaultCellSetting().alignHorizontallyCenter();
		header.addChild(new StringWidget(TITLE, this.font));
		this.notice = header.addChild(new MultiLineTextWidget(this.noticeText(), this.font)
			.setMaxWidth(Math.min(330, this.width - 16)).setCentered(true));
		this.layout.addToHeader(header);
	}

	@Override
	protected void addOptions() {
		this.buttons.clear();
		this.list.addSmall(toggle(SHADER, "Native Shader"), option(PRESET, "Preset", "fast", "balanced", "ultra"));
		this.list.addSmall(toggle("shadows", "Shadows"), toggle("entityShadows", "Entity Shadows"));
		this.list.addSmall(option("shadowRes", "Shadow Resolution", "512", "1024", "2048"),
			option("shadowRange", "Shadow Range", "48", "64", "96", "128"));
		this.list.addSmall(toggle("ssr", "Water SSR"), toggle("waving", "Waving Foliage"));
		this.list.addSmall(toggle("post", "Post-Processing"), toggle("clouds", "Clouds"));
		this.list.addSmall(toggle("bloom", "Bloom"), toggle("godrays", "God Rays"));
		this.list.addSmall(toggle("wetness", "Rain Wetness"), toggle("ssao", "Ambient Occlusion (SSAO)"));
		this.list.addBig(toggle("glowingOres", "Glowing Ores & Sculk"));
		this.refreshControls();
	}

	private CycleButton<String> toggle(String key, String label) {
		return option(key, label, "true", "false");
	}

	private CycleButton<String> option(String key, String label, String... values) {
		List<String> choices = new ArrayList<>(List.of(values));
		String initial = this.draft.get(key);
		if (!choices.contains(initial)) choices.add(initial); // keep a valid custom range from the config
		String override = ShaderSettings.override(key);
		var builder = CycleButton.builder(FerrivoxelShaderScreen::caption, initial).withValues(choices);
		if (override != null) {
			builder.withTooltip(value -> Tooltip.create(Component.literal("Controlled by -Dmcopt.own." + key + "=" + override)));
		} else if (key.equals("waving") && !Boolean.getBoolean("mcopt.own.mesh.qrec")) {
			builder.withTooltip(value -> Tooltip.create(Component.literal("Restart required with mcopt.own.mesh.qrec=true.")));
		}
		CycleButton<String> widget = builder.create(Component.literal(override == null ? label : label + " *"),
			(button, value) -> this.change(key, value));
		this.buttons.put(key, widget);
		return widget;
	}

	private static Component caption(String value) {
		return switch (value) {
			case "true" -> CommonComponents.OPTION_ON;
			case "false" -> CommonComponents.OPTION_OFF;
			default -> Component.literal(Character.toUpperCase(value.charAt(0)) + value.substring(1));
		};
	}

	private void change(String key, String value) {
		this.draft.put(key, value);
		if (key.equals(PRESET)) {
			ShaderSettings.defaults(value).forEach((name, setting) -> {
				if (!name.equals(SHADER) && ShaderSettings.override(name) == null) {
					this.draft.put(name, setting);
					this.buttons.get(name).setValue(setting);
				}
			});
		}
		this.error = CommonComponents.EMPTY;
		this.refreshControls();
		this.layout.arrangeElements();
	}

	private boolean on(String key) {
		return Boolean.parseBoolean(this.draft.get(key));
	}

	private Component noticeText() {
		if (this.error != CommonComponents.EMPTY) return this.error;
		if (!this.reloadAvailable) return RESTART_NOTE;
		return this.on(SHADER) && this.options.improvedTransparency().get() ? OIT_WARNING : CommonComponents.EMPTY;
	}

	private void refreshControls() {
		this.notice.setMessage(this.noticeText());
		this.buttons.forEach((key, widget) -> widget.active = ShaderSettings.override(key) == null && switch (key) {
			case SHADER -> true;
			case "shadowRes", "shadowRange", "entityShadows" -> this.on(SHADER) && this.on("shadows");
			case "clouds", "bloom", "godrays", "ssao" -> this.on(SHADER) && this.on("post");
			case "waving" -> this.on(SHADER) && Boolean.getBoolean("mcopt.own.mesh.qrec");
			default -> this.on(SHADER);
		});
	}

	@Override
	protected void addFooter() {
		this.layout.addToFooter(Button.builder(CommonComponents.GUI_DONE, button -> this.apply()).width(200).build());
	}

	private void apply() {
		if (!this.draft.equals(this.original)) {
			try {
				var path = FabricLoader.getInstance().getGameDir().resolve("config/ferrivoxel.properties");
				ShaderSettings.save(path, this.original, this.draft);
			} catch (IOException | IllegalArgumentException e) {
				LogUtils.getLogger().error("Could not save Ferrivoxel shader settings", e);
				this.error = Component.literal("Could not save ferrivoxel.properties. See latest.log.").withStyle(ChatFormatting.RED);
				this.refreshControls();
				this.layout.arrangeElements();
				return;
			}
			if (this.reloadAvailable) {
				try {
					OwnTerrain.applyShaderSettings(this.minecraft, this.draft);
				} catch (RuntimeException e) {
					LogUtils.getLogger().error("Could not reload Ferrivoxel shaders", e);
					this.error = Component.literal("Settings saved. Reload failed. See latest.log.").withStyle(ChatFormatting.RED);
					this.refreshControls();
					this.layout.arrangeElements();
					return;
				}
			}
			ShaderSettings.install(this.draft);
		}
		this.onClose();
	}
}
