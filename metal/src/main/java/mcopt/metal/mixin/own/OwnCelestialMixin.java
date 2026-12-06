package mcopt.metal.mixin.own;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.commands.RenderPass;
import mcopt.metal.own.OwnTerrain;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.world.level.MoonPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
abstract class OwnCelestialMixin {
	@Shadow @Final private TextureAtlas celestialsAtlas;
	@Unique private boolean ferrivoxel$proceduralSky;

	@Invoker("renderSun")
	abstract void ferrivoxel$vanillaSun(RenderPass pass, float alpha, PoseStack pose);

	@Invoker("renderMoon")
	abstract void ferrivoxel$vanillaMoon(RenderPass pass, MoonPhase phase, float alpha, PoseStack pose);

	@Invoker("renderDarkDisc")
	abstract void ferrivoxel$vanillaDarkDisc(RenderPass pass);

	@Redirect(method = "render", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/SkyRenderer;renderDarkDisc(Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
	private void ferrivoxel$darkDisc(SkyRenderer renderer, RenderPass pass) {
		if (!this.ferrivoxel$proceduralSky) ferrivoxel$vanillaDarkDisc(pass);
	}

	@Invoker("renderStars")
	abstract void ferrivoxel$vanillaStars(RenderPass pass, float brightness, PoseStack pose);

	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SkyRenderer;renderSunMoonAndStars(Lcom/mojang/renderpearl/api/commands/RenderPass;Lcom/mojang/blaze3d/vertex/PoseStack;FFFLnet/minecraft/world/level/MoonPhase;FF)V"))
	private void ferrivoxel$replaceSky(CallbackInfo ci) {
		OwnTerrain own = OwnTerrain.get();
		this.ferrivoxel$proceduralSky = OwnTerrain.postEnabled() && own != null && own.drawSky(Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState, this.celestialsAtlas);
	}

	@Redirect(method = "renderSunMoonAndStars", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/SkyRenderer;renderSun(Lcom/mojang/renderpearl/api/commands/RenderPass;FLcom/mojang/blaze3d/vertex/PoseStack;)V"))
	private void ferrivoxel$sun(SkyRenderer renderer, RenderPass pass, float alpha, PoseStack pose) {
		if (!this.ferrivoxel$proceduralSky) ferrivoxel$vanillaSun(pass, alpha, pose);
	}

	@Redirect(method = "renderSunMoonAndStars", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/SkyRenderer;renderMoon(Lcom/mojang/renderpearl/api/commands/RenderPass;Lnet/minecraft/world/level/MoonPhase;FLcom/mojang/blaze3d/vertex/PoseStack;)V"))
	private void ferrivoxel$moon(SkyRenderer renderer, RenderPass pass, MoonPhase phase, float alpha, PoseStack pose) {
		if (!this.ferrivoxel$proceduralSky) ferrivoxel$vanillaMoon(pass, phase, alpha, pose);
	}

	@Redirect(method = "renderSunMoonAndStars", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/SkyRenderer;renderStars(Lcom/mojang/renderpearl/api/commands/RenderPass;FLcom/mojang/blaze3d/vertex/PoseStack;)V"))
	private void ferrivoxel$stars(SkyRenderer renderer, RenderPass pass, float brightness, PoseStack pose) {
		if (!this.ferrivoxel$proceduralSky) ferrivoxel$vanillaStars(pass, brightness, pose);
	}
}
