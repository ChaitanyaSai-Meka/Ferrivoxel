package mcopt.metal.mixin.own;

import mcopt.metal.own.OwnTerrain;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LevelRenderer.class)
abstract class OwnPostSkyMixin {
	@Shadow @Final private LevelRenderState levelRenderState;

	@Redirect(method = {"addMainPass", "prepareTranslucents", "executeOit", "executeClassicTransparency"},
		at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/state/OptionsRenderState;cloudStatus:Lnet/minecraft/client/CloudStatus;"),
		require = 4)
	private CloudStatus ferrivoxel$cloudStatus(OptionsRenderState options) {
		OwnTerrain own = OwnTerrain.get();
		return OwnTerrain.cloudsEnabled() && own != null && own.hasPostSky(this.levelRenderState)
			? CloudStatus.OFF : options.cloudStatus;
	}

	@Redirect(method = "executeClassicTransparency", at = @At(value = "INVOKE", target =
		"Lnet/minecraft/client/renderer/WeatherEffectRenderer;render(Lnet/minecraft/client/renderer/state/level/WeatherRenderState;Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
	private void ferrivoxel$weather(WeatherEffectRenderer renderer, WeatherRenderState state, RenderPass pass) {
		OwnTerrain own = OwnTerrain.get();
		if (!OwnTerrain.postEnabled() || own == null || !own.deferWeather(renderer, state, this.levelRenderState)) renderer.render(state, pass);
	}

	@Redirect(method = "executeOit", at = @At(value = "INVOKE", target =
		"Lnet/minecraft/client/renderer/WeatherEffectRenderer;renderOit(Lnet/minecraft/client/renderer/oit/OitStage;Lnet/minecraft/client/renderer/state/level/WeatherRenderState;Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
	private void ferrivoxel$oitWeather(WeatherEffectRenderer renderer, OitStage stage, WeatherRenderState state, RenderPass pass) {
		OwnTerrain own = OwnTerrain.get();
		if (!OwnTerrain.postEnabled() || own == null || !own.deferWeather(renderer, state, this.levelRenderState)) renderer.renderOit(stage, state, pass);
	}
}
