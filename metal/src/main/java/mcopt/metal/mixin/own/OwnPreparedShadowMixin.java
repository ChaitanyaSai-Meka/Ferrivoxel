package mcopt.metal.mixin.own;

import com.mojang.renderpearl.api.commands.RenderPass;
import mcopt.metal.own.OwnShadowFeatures;
import mcopt.metal.own.OwnTerrain;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.feature.phase.FeatureRenderPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(FeatureRenderDispatcher.PreparedFrame.class)
abstract class OwnPreparedShadowMixin implements OwnShadowFeatures {
	@Shadow private FeatureFrameContext context;
	@Shadow private SubmitNodeStorage submitNodeStorage;

	@Invoker("executePhase")
	protected abstract void ferrivoxel$executeShadowPhase(FeatureRenderPhase<?> phase, FeatureFrameContext context, RenderPass pass);

	// The first phase of classic transparency is SubmitNodeCollection.shadows. Leave every model,
	// particle and translucent layer on the original path, including vanilla blobs on fallback frames.
	@Redirect(method = "executeTranslucent", at = @At(value = "INVOKE", ordinal = 0,
		target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;executePhase(Lnet/minecraft/client/renderer/feature/phase/FeatureRenderPhase;Lnet/minecraft/client/renderer/feature/FeatureFrameContext;Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
	private void ferrivoxel$skipVanillaBlob(FeatureRenderDispatcher.PreparedFrame frame, FeatureRenderPhase<?> phase,
		FeatureFrameContext context, RenderPass pass) {
		OwnTerrain own = OwnTerrain.get();
		if (own == null || !own.directionalEntityShadowsActive()) this.ferrivoxel$executeShadowPhase(phase, context, pass);
	}

	@Override
	public void drawShadowModels(RenderPass pass) {
		for (var submits : this.submitNodeStorage.getSubmitsPerOrder().values()) {
			this.ferrivoxel$executeShadowPhase(submits.solid, this.context, pass);
			// Player skins are submitted as translucent model batches, even where their texels are opaque.
			if (!submits.translucentModels.isEmpty()) this.ferrivoxel$executeShadowPhase(submits.translucentModels, this.context, pass);
			if (!submits.oitTranslucent.isEmpty()) this.ferrivoxel$executeShadowPhase(submits.oitTranslucent, this.context, pass);
		}
	}
}
