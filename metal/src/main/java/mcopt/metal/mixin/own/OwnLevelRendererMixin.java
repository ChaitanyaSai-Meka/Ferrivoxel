package mcopt.metal.mixin.own;

import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import mcopt.metal.own.OwnSeam;
import mcopt.metal.own.OwnTerrain;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Unique;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.util.Util;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Our near terrain draws the opaque group (solid, cutout) in vanilla's place; translucent stays vanilla's. */
@Mixin(LevelRenderer.class)
abstract class OwnLevelRendererMixin {
	@Shadow
	@Final
	private LevelRenderState levelRenderState;
	@Shadow
	@Final
	private OptionsRenderState optionsRenderState;
	@Shadow
	private @Nullable ViewArea viewArea;
	@Shadow
	private GpuSampler chunkLayerSampler;

	@Unique private boolean ferrivoxel$nearbyShadowEntity;

	@Inject(method = "submitEntities", at = @At("HEAD"))
	private void ferrivoxel$shadowEntityRange(PoseStack pose, LevelRenderState level, SubmitNodeCollector submits, CallbackInfo ci) {
		if (!OwnTerrain.entityShadowsEnabled()) return;
		OwnTerrain own = OwnTerrain.get();
		this.ferrivoxel$nearbyShadowEntity = own != null && own.hasNearbyShadowEntity(level);
	}

	@Inject(method = "lambda$addMainPass$0", at = @At(value = "INVOKE",
		target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/Optional;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/renderpearl/api/commands/RenderPass;"))
	private void ferrivoxel$shadowBeforeMainPass(GpuBufferSlice fog, boolean outline, ChunkSectionsToRender sections,
		FeatureRenderDispatcher.PreparedFrame features, boolean translucent, boolean entities, CallbackInfo ci) {
		if (!OwnTerrain.shadowsEnabled() || this.viewArea == null || this.levelRenderState.renderWireframeTerrain) return;
		OwnTerrain own = OwnTerrain.get();
		if (own != null) {
			GpuTextureView atlas = Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView();
			own.prepareShadow(this.levelRenderState.cameraRenderState, this.viewArea.getViewDistance(), atlas, this.chunkLayerSampler,
				this.ferrivoxel$nearbyShadowEntity ? features : null);
		}
	}

	@Inject(method = "render", at = @At("HEAD"))
	private void mcopt$ownInit(GraphicsResourceAllocator resourceAllocator, boolean renderOutline, CameraRenderState cameraState, GpuBufferSlice terrainFog,
		Vector4f fogColor, boolean shouldRenderSky, boolean consistentDepthRequired, CallbackInfo ci) {
		OwnTerrain own = OwnTerrain.init();
		if (own != null) own.warnIfOitEnabled();
		if (OwnTerrain.entityShadowsEnabled() && own != null) own.resetDirectionalEntityShadows();
		if (OwnTerrain.postEnabled() && own != null) own.preparePost();
	}

	@Redirect(method = "executeSolid", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;renderGroup(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayerGroup;Lcom/mojang/renderpearl/api/commands/RenderPass;Lcom/mojang/renderpearl/api/textures/GpuSampler;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Z)V"))
	private void mcopt$ownOpaque(ChunkSectionsToRender sections, ChunkSectionLayerGroup group, RenderPass renderPass, GpuSampler sampler, GpuTextureView atlas,
		boolean wireframe) {
		OwnTerrain own = OwnTerrain.get();
		if (own != null && group == ChunkSectionLayerGroup.OPAQUE && !wireframe && this.viewArea != null
			&& own.drawOpaque(this.levelRenderState.cameraRenderState, this.viewArea.getViewDistance(), OwnSeam.fadeMs(Util.toMillis(this.optionsRenderState.chunkSectionFadeInTime)),
				sampler, atlas, ((LevelRenderer) (Object) this).visibleSections())) {
			return;
		}
		sections.renderGroup(group, renderPass, sampler, atlas, wireframe);
	}

	@Redirect(method = "executeClassicTransparency", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;renderGroup(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayerGroup;Lcom/mojang/renderpearl/api/commands/RenderPass;Lcom/mojang/renderpearl/api/textures/GpuSampler;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Z)V"))
	private void mcopt$ownTranslucent(ChunkSectionsToRender sections, ChunkSectionLayerGroup group, RenderPass renderPass, GpuSampler sampler, GpuTextureView atlas,
		boolean wireframe) {
		OwnTerrain own = OwnTerrain.get();
		if (own != null && OwnTerrain.TRANSLUCENT && group == ChunkSectionLayerGroup.TRANSLUCENT && !wireframe
			&& own.drawTranslucent(this.levelRenderState.cameraRenderState, OwnSeam.fadeMs(Util.toMillis(this.optionsRenderState.chunkSectionFadeInTime)), sampler, atlas,
				((LevelRenderer) (Object) this).visibleSections())) {
			return;
		}
		sections.renderGroup(group, renderPass, sampler, atlas, wireframe);
	}
}
