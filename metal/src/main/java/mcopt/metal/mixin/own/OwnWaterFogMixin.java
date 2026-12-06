package mcopt.metal.mixin.own;

import mcopt.metal.own.OwnTerrain;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
abstract class OwnWaterFogMixin {
	@Inject(method = "setupFog", at = @At("RETURN"))
	private void ferrivoxel$waterFog(Camera camera, int renderDistance, DeltaTracker time, float worldDarkening,
		ClientLevel level, CallbackInfoReturnable<FogData> result) {
		if (!OwnTerrain.shaderEnabled() || camera.getFluidInCamera() != FogType.WATER || OwnTerrain.get() == null
			|| level.dimensionType().skybox() != DimensionType.Skybox.OVERWORLD) return;
		float angle = camera.attributeProbe().getValue(EnvironmentAttributes.SUN_ANGLE, time.getGameTimeDeltaPartialTick(false));
		float day = Math.clamp(((float) Math.cos(Math.toRadians(angle)) + 0.12f) / 0.32f, 0f, 1f);
		// The existing level clear and world fog uniform both consume this color.
		// Scale the existing color to retain biome, blindness and other fog modifiers.
		var fog = result.getReturnValue().color;
		float blue = fog.z;
		fog.set(fog.x * 0.63f + blue * (0.065f + 0.025f * day),
			fog.y * 0.72f + blue * (0.123f + 0.14f * day),
			blue * (0.30f + 0.12f * day), fog.w);
	}
}
