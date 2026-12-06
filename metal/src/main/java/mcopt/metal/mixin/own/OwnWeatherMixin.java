package mcopt.metal.mixin.own;

import java.nio.ByteBuffer;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import mcopt.metal.own.OwnTerrain;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(WeatherEffectRenderer.class)
abstract class OwnWeatherMixin {
	@Unique private static final int STRIDE = DefaultVertexFormat.PARTICLE.getVertexSize();
	@Unique private static final int POSITION = DefaultVertexFormat.PARTICLE.getElement(DefaultVertexFormat.POSITION_SEMANTIC_NAME).offset();
	@Unique private static final int COLOR = DefaultVertexFormat.PARTICLE.getElement(DefaultVertexFormat.COLOR_SEMANTIC_NAME).offset();

	@Invoker("uploadVertexBuffer")
	abstract void ferrivoxel$uploadWeather(ByteBuffer vertices);

	@Redirect(method = "prepare", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/WeatherEffectRenderer;uploadVertexBuffer(Ljava/nio/ByteBuffer;)V"))
	private void ferrivoxel$fadeRain(WeatherEffectRenderer renderer, ByteBuffer vertices, Vec3 camera, WeatherRenderState weather) {
		OwnTerrain own = OwnTerrain.get();
		var level = Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState;
		if (OwnTerrain.postEnabled() && own != null && !weather.rainColumns.isEmpty()
			&& level.skyRenderState.skybox == DimensionType.Skybox.OVERWORLD && own.hasDepthFog(level)) {
			// Rain is packed first, then snow. Change the existing submission in place for both transparency paths.
			long begin = MemoryUtil.memAddress(vertices);
			int count = weather.rainColumns.size();
			for (int i = 0; i < count; ++i) {
				var column = weather.rainColumns.get(i);
				long quad = begin + (long) i * 4 * STRIDE;
				double x = column.x() + 0.5 - camera.x;
				double z = column.z() + 0.5 - camera.z;
				float radius = weather.radius;
				float radiusSquared = (float) (x * x + z * z);
				float near = ferrivoxel$smooth(2.25f, 12.96f, radiusSquared);
				float distance = ferrivoxel$smooth(0.36f, 0.96f, radiusSquared / (radius * radius));
				float top = (float) (column.topY() - camera.y) / radius;
				float bottom = (float) (camera.y - column.bottomY()) / radius;
				float fade = near * (1f - distance) * 0.90f;
				float topAlpha = fade * (1f - ferrivoxel$smooth(0.58f, 0.98f, top));
				float bottomAlpha = fade * (1f - 0.40f * ferrivoxel$smooth(0.55f, 1f, bottom));
				for (int corner = 0; corner < 4; ++corner) {
					long vertex = quad + (long) corner * STRIDE;
					long position = vertex + POSITION;
					long color = vertex + COLOR;
					float opacity = corner < 2 ? topAlpha : bottomAlpha;
					if (near == 0f) {
						// The vanilla center billboard divides a zero-length horizontal direction by zero.
						MemoryUtil.memPutFloat(position, (float) x);
						MemoryUtil.memPutFloat(position + 8, (float) z);
					}
					MemoryUtil.memPutByte(color, (byte) (250 - 15 * distance));
					MemoryUtil.memPutByte(color + 1, (byte) (245 - 6 * distance));
					MemoryUtil.memPutByte(color + 2, (byte) (158 + 37 * distance));
					MemoryUtil.memPutByte(color + 3, (byte) Math.round((MemoryUtil.memGetByte(color + 3) & 255) * opacity));
				}
			}
		}
		this.ferrivoxel$uploadWeather(vertices);
	}

	@Unique
	private static float ferrivoxel$smooth(float low, float high, float value) {
		float t = Math.clamp((value - low) / (high - low), 0f, 1f);
		return t * t * (3f - 2f * t);
	}
}
