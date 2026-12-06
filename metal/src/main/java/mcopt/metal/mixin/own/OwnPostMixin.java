package mcopt.metal.mixin.own;

import mcopt.metal.own.OwnTerrain;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class OwnPostMixin {
	@ModifyArg(method = "renderLevel", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"))
	private Matrix4f ferrivoxel$worldProjection(Matrix4f projection) {
		OwnTerrain own = OwnTerrain.get();
		if (OwnTerrain.postEnabled() && own != null) own.setSkyProjection(projection);
		return projection;
	}

	// Atmospheric distance and tint belong to the depth composite. Preserve the original camera fog
	// state and environmental overrides, and leave vanilla's fog buffer alone on fallback frames.
	@Redirect(method = "renderLevel", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/fog/FogRenderer;updateBuffer(Lnet/minecraft/client/renderer/fog/FogData;)V"))
	private void ferrivoxel$worldFog(FogRenderer fogRenderer, FogData fog) {
		GameRenderer renderer = (GameRenderer) (Object) this;
		OwnTerrain own = OwnTerrain.get();
		if (!OwnTerrain.postEnabled() || own == null || !own.hasDepthFog(renderer.gameRenderState().levelRenderState)) {
			fogRenderer.updateBuffer(fog);
			return;
		}
		float environmentalStart = fog.environmentalStart, environmentalEnd = fog.environmentalEnd;
		float renderStart = fog.renderDistanceStart, renderEnd = fog.renderDistanceEnd;
		fog.environmentalStart = fog.renderDistanceStart = 1_000_000f;
		fog.environmentalEnd = fog.renderDistanceEnd = 1_000_001f;
		try {
			fogRenderer.updateBuffer(fog);
		} finally {
			fog.environmentalStart = environmentalStart;
			fog.environmentalEnd = environmentalEnd;
			fog.renderDistanceStart = renderStart;
			fog.renderDistanceEnd = renderEnd;
		}
	}

	// The 3D hand clears depth. Resolve world fog and the cloud deck while world depth is intact.
	@Inject(method = "renderLevel", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/GameRenderer;render3dHud(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/OptionsRenderState;Z)V"))
	private void ferrivoxel$worldBeforeHand(CallbackInfo ci) {
		OwnTerrain own = OwnTerrain.get();
		if (OwnTerrain.postEnabled() && own != null) own.compositeBeforeHand((GameRenderer) (Object) this);
	}

	// The normal composite stays after the first-person hand and vanilla post effects.
	// GuiRenderer.render encodes the hotbar, crosshair, chat and screens after this point.
	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;applyPostEffects()V",
		shift = At.Shift.AFTER))
	private void ferrivoxel$compositeWorld(CallbackInfo ci) {
		OwnTerrain own = OwnTerrain.get();
		if (OwnTerrain.postEnabled() && own != null) own.compositeWorld((GameRenderer) (Object) this, false);
	}
}
