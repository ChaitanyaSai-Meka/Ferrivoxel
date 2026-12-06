package mcopt.metal.own;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.GpuQueryPool;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.frontend.FrontendRenderPipeline;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.Collection;
import java.util.function.Supplier;
import mcopt.metal.MetalBridge;
import org.lwjgl.PointerBuffer;

/** Replays eligible prepared world model batches into the already-open terrain shadow encoder. */
final class OwnEntityShadowPass implements RenderPass {
	private static final int MAX_INDICES = 48000;
	private Object encoder;
	private long own;
	private int budget;
	private boolean entity;
	private GpuBufferSlice vertices;
	private GpuBuffer indices;
	private IndexType indexType;
	private GpuTextureView image;
	private GpuSampler sampler;

	void begin(long own, Object encoder) {
		this.own = own;
		this.encoder = encoder;
		this.budget = MAX_INDICES;
	}

	@Override
	public void setPipeline(CompiledRenderPipeline pipeline) {
		this.vertices = null;
		this.indices = null;
		this.image = null;
		this.sampler = null;
		this.entity = pipeline instanceof FrontendRenderPipeline front && !front.vertexFormats().isEmpty()
			&& front.vertexFormats().getFirst() == DefaultVertexFormat.ENTITY && DefaultVertexFormat.ENTITY.getVertexSize() == 36
			&& isEntityCaster(front.name());
	}

	private static boolean isEntityCaster(String name) {
		return switch (name) {
			case "minecraft:pipeline/entity_solid", "minecraft:pipeline/entity_solid_offset_forward",
				"minecraft:pipeline/entity_cutout", "minecraft:pipeline/entity_cutout_cull",
				"minecraft:pipeline/entity_cutout_z_offset", "minecraft:pipeline/armor_cutout_no_cull",
				"minecraft:pipeline/entity_translucent", "minecraft:pipeline/entity_translucent_cull" -> true;
			default -> false;
		};
	}

	@Override
	public void setUniform(String name, GpuTextureView view, GpuSampler sampler) {
		if (this.entity && name.equals("Sampler0")) {
			this.image = view;
			this.sampler = sampler;
		}
	}

	@Override
	public void setVertexBuffer(int slot, GpuBufferSlice slice) {
		if (this.entity && slot == 0) this.vertices = slice;
	}

	@Override
	public void setIndexBuffer(GpuBuffer buffer, IndexType type) {
		this.indices = buffer;
		this.indexType = type;
	}

	@Override
	public void drawIndexed(int count, int instances, int first, int vertexOffset, int firstInstance) {
		if (!this.entity || this.vertices == null || this.indices == null || this.image == null || this.sampler == null
			|| count <= 0 || count > this.budget || instances != 1 || firstInstance != 0) return;
		this.budget -= count;
		OwnNative.drawShadowEntity(this.own, MetalBridge.useBuffer(this.encoder, this.vertices.buffer()), this.vertices.offset(),
			MetalBridge.useBuffer(this.encoder, this.indices), MetalBridge.viewHandle(this.image), MetalBridge.samplerHandle(this.sampler),
			count, first, vertexOffset, this.indexType.bytes);
	}

	boolean renderedModels() {
		return this.budget < MAX_INDICES;
	}

	@Override
	public void close() {
		OwnNative.finishShadow(this.own);
		this.setPipeline(null);
		this.encoder = null;
	}

	// Prepared solid models issue direct indexed draws. Other feature types can safely use these no-ops.
	@Override public void pushDebugGroup(Supplier<String> name) {}
	@Override public void popDebugGroup() {}
	@Override public void writeTimestamp(GpuQueryPool pool, int index) {}
	@Override public void setUniform(String name, GpuBuffer buffer) {}
	@Override public void setUniform(String name, GpuBufferSlice slice) {}
	@Override public void pushConstants(ByteBuffer data) {}
	@Override public void enableScissor(int x, int y, int width, int height) {}
	@Override public void disableScissor() {}
	@Override public void multiDrawIndexed(IntBuffer counts, int draws, int first, int base) {}
	@Override public void multiDrawIndexed(PointerBuffer offsets, IntBuffer counts, IntBuffer bases, int draws) {}
	@Override public void drawIndexedIndirect(GpuBufferSlice slice, int draws) {}
	@Override public <T> void drawMultipleIndexed(Collection<Draw<T>> draws, GpuBuffer indices, IndexType type, Collection<String> uniforms, T data) {}
	@Override public void draw(int count, int instances, int first, int firstInstance) {}
	@Override public void multiDraw(IntBuffer counts, int first, int draws, int instances) {}
	@Override public void multiDraw(IntBuffer firsts, IntBuffer counts, int draws) {}
	@Override public void drawIndirect(GpuBufferSlice slice, int draws) {}
}
