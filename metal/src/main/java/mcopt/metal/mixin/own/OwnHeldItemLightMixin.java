package mcopt.metal.mixin.own;

import com.mojang.blaze3d.vertex.PoseStack;
import mcopt.metal.own.OwnTerrain;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class OwnHeldItemLightMixin {
	@ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private int ferrivoxel$lightHeldEmitter(int packedLight, PlayerRenderState player,
		FirstPersonHandsAndItemsRenderState hands, float delta, float pitch, InteractionHand hand,
		float swing, ItemStack stack, float equip, PoseStack pose, SubmitNodeCollector submits, int originalLight) {
		if (!OwnTerrain.shaderEnabled() || OwnTerrain.get() == null || stack.isEmpty()) return packedLight;
		int emission = OwnTerrain.heldEmission(stack.getItem());
		int block = LightCoordsUtil.block(packedLight);
		return emission > block ? LightCoordsUtil.pack(emission, LightCoordsUtil.sky(packedLight)) : packedLight;
	}
}
