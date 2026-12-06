package mcopt.metal.mixin.own;

import mcopt.metal.gui.FerrivoxelShaderScreen;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VideoSettingsScreen.class)
abstract class FerrivoxelVideoSettingsMixin extends OptionsSubScreen {
	protected FerrivoxelVideoSettingsMixin(Screen parent, Options options, Component title) {
		super(parent, options, title);
	}

	@Inject(method = "addOptions", at = @At("HEAD"))
	private void ferrivoxel$addShaderSettings(CallbackInfo ci) {
		this.list.addBig(Button.builder(FerrivoxelShaderScreen.ENTRY_LABEL, button ->
			this.minecraft.gui.setScreen(new FerrivoxelShaderScreen(this, this.options))).build());
	}
}
