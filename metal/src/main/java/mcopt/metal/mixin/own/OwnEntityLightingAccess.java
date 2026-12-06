package mcopt.metal.mixin.own;

import com.mojang.blaze3d.platform.Lighting;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Lighting.class)
public interface OwnEntityLightingAccess {
	@Invoker("updateBuffer")
	void ferrivoxel$updateLight(Lighting.Entry entry, Vector3fc key, Vector3fc fill);
}
