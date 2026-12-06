package mcopt.metal.mixin.own;

import com.mojang.blaze3d.platform.Lighting;
import mcopt.metal.own.OwnTerrain;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.level.CardinalLighting;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(GameRenderer.class)
abstract class OwnEntityLightMixin {
	@Unique private static final Vector3fc ferrivoxel$endKey = new Vector3f(0.5656854f, 0.6f, -0.5656854f);
	@Unique private static final Vector3fc ferrivoxel$endFill = new Vector3f(-0.16f, 0.22f, 0.16f);

	@Redirect(method = "setLevel", at = @At(value = "INVOKE",
		target = "Lcom/mojang/blaze3d/platform/Lighting;updateLevel(Lnet/minecraft/world/level/CardinalLighting$Type;)V"))
	private void ferrivoxel$entityLight(Lighting lighting, CardinalLighting.Type vanilla, ClientLevel level) {
		if (OwnTerrain.shaderEnabled() && OwnTerrain.usesEndLighting(level) && OwnTerrain.init() != null) {
			// Change only the existing world-model light slot. Menus and inventory keep their own light.
			((OwnEntityLightingAccess) lighting).ferrivoxel$updateLight(Lighting.Entry.LEVEL, ferrivoxel$endKey, ferrivoxel$endFill);
		} else {
			lighting.updateLevel(vanilla);
		}
	}
}
