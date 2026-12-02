package mcopt.metal.mixin;

import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderSource;
import com.mojang.renderpearl.frontend.FrontendGpuDevice;
import mcopt.metal.MakeUpDamagePass;
import net.minecraft.client.renderer.RenderPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(FrontendGpuDevice.class)
abstract class MakeUpPipelineMixin {
	private static final boolean ENABLED = Boolean.getBoolean("mcopt.makeup96.damage");

	@ModifyVariable(method = "compilePipeline", at = @At("HEAD"), argsOnly = true)
	private ShaderSource ferrivoxel$damageSource(ShaderSource source, RenderPipeline pipeline) {
		if (ENABLED && pipeline == RenderPipelines.CRUMBLING
				&& "Metal 3 (mcopt)".equals(((GpuDevice)(Object)this).getDeviceInfo().driverInfo()))
			return MakeUpDamagePass.bind(source);
		return source;
	}
}
