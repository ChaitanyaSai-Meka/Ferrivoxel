package mcopt.metal.own;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.ReportedException;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.Nullable;

/**
 * Our own mesher (-Dmcopt.own.mesh=true, needs -Dmcopt.own.compact): vanilla's SectionCompiler.compile restated, with the solid
 * and cutout quads going into OwnQuads (compact vertices, facing buckets) instead of BufferBuilders. Vanilla's
 * ModelBlockRenderer and FluidRenderer still compute every quad, its AO, light and tint, so the picture is vanilla's.
 * Translucent stays on vanilla's BufferBuilder (and its sort). Results carries the OwnQuads (OwnQuadHolder) to the upload
 * hook; each own layer appears in renderedLayers as a 4-byte placeholder MeshData whose draw state has the layer's real
 * counts, so vanilla's task flow (section draws, upload callbacks, mesh swap) is unchanged.
 */
public final class OwnMesher {
	public static final String MODE = System.getProperty("mcopt.own.mesh", "false");
	/** Our quads are what the arena gets. */
	// (not under native shading: its material pass reads vanilla's vertices, OwnTerrain.storeMaterials)
	// -Dmcopt.own.mesh.shade=true: under native shading too: the block grid, the AO split and each quad's material
	// byte made by our mesher with the same rules as OwnIntCompilerMixin / OwnIntAoMixin / OwnTerrain.storeMaterials
	static final boolean SHADE = Boolean.getBoolean("mcopt.own.mesh.shade");
	public static final boolean ON = "true".equals(MODE) && OwnTerrain.COMPACT && (SHADE || !"native".equals(System.getProperty("mcopt.shade")));
	/** Vanilla meshes and stores as usual; our mesher runs beside it on the same region and every layer is compared. */
	public static final boolean VERIFY = "verify".equals(MODE);
	/** -Dmcopt.own.mesh.region=true: vanilla's renderers read the neighbourhood through OwnRegion's per-compile caches. */
	static final boolean REGION = Boolean.getBoolean("mcopt.own.mesh.region");
	/** -Dmcopt.own.mesh.hidden=true: count quads hidden behind a neighbour's full face (vanilla's cull criterion), logged every 5 s. */
	static final boolean HIDDEN = Boolean.getBoolean("mcopt.own.mesh.hidden");
	private static final long[] HIDDEN_TOTAL = new long[2], HIDDEN_COUNT = new long[2 * 7];
	private static long hiddenLog, hiddenControl;

	private static void countHidden(OwnQuads quads, RenderSectionRegion region, SectionPos sectionPos) {
		long[] out = new long[8];
		long[] all = new long[2], hid = new long[14];
		long control = 0;
		for (int l = 0; l < 2; l++) {
			java.util.Arrays.fill(out, 0);
			quads.layers[l].countHidden(region, sectionPos.minBlockX(), sectionPos.minBlockY(), sectionPos.minBlockZ(), out);
			all[l] = quads.layers[l].total();
			System.arraycopy(out, 0, hid, l * 7, 7);
			control += out[7];
		}
		synchronized (HIDDEN_TOTAL) {
			for (int l = 0; l < 2; l++) HIDDEN_TOTAL[l] += all[l];
			for (int i = 0; i < 14; i++) HIDDEN_COUNT[i] += hid[i];
			hiddenControl += control;
			long now = System.nanoTime();
			if (now > hiddenLog) {
				hiddenLog = now + 5_000_000_000L;
				System.out.printf("mcopt-own mesh hidden: solid %d of %d quads (+X %d -X %d +Y %d -Y %d +Z %d -Z %d), cutout %d of %d (+X %d -X %d +Y %d -Y %d +Z %d -Z %d)%n",
					HIDDEN_COUNT[0], HIDDEN_TOTAL[0], HIDDEN_COUNT[1], HIDDEN_COUNT[2], HIDDEN_COUNT[3], HIDDEN_COUNT[4], HIDDEN_COUNT[5], HIDDEN_COUNT[6],
					HIDDEN_COUNT[7], HIDDEN_TOTAL[1], HIDDEN_COUNT[8], HIDDEN_COUNT[9], HIDDEN_COUNT[10], HIDDEN_COUNT[11], HIDDEN_COUNT[12], HIDDEN_COUNT[13]);
				System.out.println("mcopt-own mesh hidden: control (same boundary test, open neighbour): " + hiddenControl + " quads");
			}
		}
	}

	static {
		if (("true".equals(MODE) || VERIFY) && !OwnTerrain.COMPACT) System.out.println("mcopt-own mesh: needs -Dmcopt.own.compact=true, off");
		if (ON || VERIFY) System.out.println("mcopt-own mesh: " + MODE);
	}

	private OwnMesher() {
	}

	/** Vanilla's compile, our outputs for solid and cutout. Null when our terrain isn't up (vanilla's compile runs then). */
	public static SectionCompiler.@Nullable Results compile(boolean ambientOcclusion, boolean cutoutLeaves, BlockStateModelSet blockModelSet,
		FluidStateModelSet fluidModelSet, BlockColors blockColors, SectionPos sectionPos, RenderSectionRegion region, VertexSorting vertexSorting,
		SectionBufferBuilderPack builders) {
		if (OwnTerrain.get() == null) return null;
		SectionCompiler.Results results = new SectionCompiler.Results();
		OwnQuads quads = OwnQuads.get();
		Map<ChunkSectionLayer, BufferBuilder> startedLayers = new EnumMap<>(ChunkSectionLayer.class);
		// (OwnIntCompilerMixin brackets vanilla's compile with this; our HEAD hook may cancel before it runs)
		if (OwnMaterials.ON) OwnMaterials.compiling(true);
		try {
			mesh(ambientOcclusion, cutoutLeaves, blockModelSet, fluidModelSet, blockColors, sectionPos, region, builders, results, quads, startedLayers);
		} finally {
			// cleared, not restored: vanilla's compile is cancelled, so OwnIntCompilerMixin's RETURN hook won't clear it
			if (OwnMaterials.ON) OwnMaterials.compiling(false);
		}
		for (Map.Entry<ChunkSectionLayer, BufferBuilder> entry : startedLayers.entrySet()) {
			ChunkSectionLayer layer = entry.getKey();
			MeshData mesh = entry.getValue().build();
			if (mesh != null) {
				if (layer == ChunkSectionLayer.TRANSLUCENT) results.transparencyState = mesh.sortQuads(builders.buffer(layer), vertexSorting);
				results.renderedLayers.put(layer, mesh);
			}
		}
		for (int l = 0; l < 2; l++) {
			int n = quads.layers[l].total();
			if (n == 0) continue;
			ChunkSectionLayer layer = l == 0 ? ChunkSectionLayer.SOLID : ChunkSectionLayer.CUTOUT;
			ByteBufferBuilder buffer = builders.buffer(layer);
			buffer.reserve(4);
			ByteBufferBuilder.Result placeholder = buffer.build();
			results.renderedLayers.put(layer, new MeshData(placeholder,
				new MeshData.DrawState(layer.vertexFormat(), n * 4, n * 6, PrimitiveTopology.QUADS, IndexType.least(n * 4))));
		}
		// (-Dmcopt.own.mesh.tieGroups: the identical-corner groups, here on the worker, from the final quads)
		if (OwnTieGroups.ON) quads.groups = OwnTieGroups.build(quads, OwnTerrain.RUN);
		((OwnQuadHolder) (Object) results).mcopt$setQuads(quads);
		if (HIDDEN) countHidden(quads, region, sectionPos);
		if (OwnMergeStat.ON) OwnMergeStat.count(quads);
		return results;
	}

	/**
	 * The block loop of vanilla's compile. With startedLayers null (verify), translucent quads are dropped and nothing else of
	 * results is touched but what vanilla's loop touches (block entities, visibility).
	 */
	static void mesh(boolean ambientOcclusion, boolean cutoutLeaves, BlockStateModelSet blockModelSet, FluidStateModelSet fluidModelSet,
		BlockColors blockColors, SectionPos sectionPos, RenderSectionRegion region, SectionBufferBuilderPack builders, SectionCompiler.Results results,
		OwnQuads quads, @Nullable Map<ChunkSectionLayer, BufferBuilder> startedLayers) {
		OwnTerrain.Shader shader = OwnTerrain.meshShader();
		BlockPos minPos = sectionPos.origin();
		VisGraph visGraph = OwnVisGraph.ON ? null : new VisGraph();
		OwnVisGraph ownVis = OwnVisGraph.ON ? OwnVisGraph.get() : null;
		BlockModelLighter.enableCaching();
		ModelBlockRenderer blockRenderer = new ModelBlockRenderer(ambientOcclusion, true, blockColors);
		FluidRenderer fluidRenderer = new FluidRenderer(fluidModelSet);
		OwnRegion own = REGION ? OwnRegion.of(region, minPos) : null;
		BlockAndTintGetter level = own != null ? own : region;
		OwnBlockRenderer ownRenderer = own != null && OwnBlockRenderer.ON ? OwnBlockRenderer.get(ambientOcclusion, blockColors) : null;
		if (ownRenderer != null) ownRenderer.qrecSink = OwnQrec.ON ? quads : null;
		VertexConsumer[] translucent = new VertexConsumer[1];
		BlockQuadOutput quadOutput = (x, y, z, quad, instance) -> {
			ChunkSectionLayer layer = quad.materialInfo().layer();
			if (layer == ChunkSectionLayer.SOLID) quads.put(0, x, y, z, quad, instance);
			else if (layer == ChunkSectionLayer.CUTOUT) quads.put(1, x, y, z, quad, instance);
			else if (startedLayers != null) {
				VertexConsumer sink = translucent(startedLayers, builders, translucent);
				quads.noteTranslucentMaterial(sink);
				sink.putBlockBakedQuad(x, y, z, quad, instance);
			}
		};
		BlockQuadOutput opaqueQuadOutput = (x, y, z, quad, instance) -> quads.put(0, x, y, z, quad, instance);
		FluidRenderer.Output fluidOutput = layer -> layer == ChunkSectionLayer.SOLID ? quads.fluid[0]
			: layer == ChunkSectionLayer.CUTOUT ? quads.fluid[1]
			: startedLayers != null ? translucent(startedLayers, builders, translucent) : Discard.INSTANCE;
		// With Fabric API's renderer API loaded, blocks go through its renderer as Fabric API's own compile patch does
		OwnApi.Mesher api = OwnApi.mesher(ambientOcclusion, blockColors, quads, () -> startedLayers != null ? translucent(startedLayers, builders, translucent) : Discard.INSTANCE);
		// BlockPos.betweenClosed's order (x fastest, then y, then z) with its one mutable cursor, without the iterator
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int minX = minPos.getX(), minY = minPos.getY(), minZ = minPos.getZ();
		for (int i = 0; i < 4096; i++) {
			pos.set(minX + (i & 15), minY + (i >> 4 & 15), minZ + (i >> 8));
			BlockState blockState = level.getBlockState(pos);
			if (OwnGridStat.ON || OwnQrStat.ON) OwnGridStat.block(blockState, quads);
			if (OwnMaterials.ON) OwnMaterials.block(pos.getX(), pos.getY(), pos.getZ(), blockState);  // as OwnIntCompilerMixin's redirect
			if (!blockState.isAir()) {
				try {
					if (blockState.isSolidRender()) {
						if (ownVis != null) ownVis.setOpaque(i & 15, i >> 4 & 15, i >> 8);
						else visGraph.setOpaque(pos);
					}
					if (blockState.hasBlockEntity() && startedLayers != null) {
						BlockEntity blockEntity = region.getBlockEntity(pos);
						if (blockEntity != null) results.blockEntities.add(blockEntity);
					}
					FluidState fluidState = blockState.getFluidState();
					if (!fluidState.isEmpty()) {
						if (shader.enabled()) quads.lavaFluid = fluidState.is(FluidTags.LAVA);
						fluidRenderer.tesselate(level, pos, fluidOutput, blockState, fluidState);
					}
					if (shader.enabled()) {
						int foliage = windKind(blockState);
						if (shader.foliageTags()) quads.windKind = foliage;
						quads.lightingMaterial = lightingMaterial(blockState, shader.wetness(), foliage);
					}
					if (blockState.getRenderShape() == RenderShape.MODEL && api != null) {
						// vanilla's region, not OwnRegion: Fabric API extends RenderSectionRegion (block entity render data, biomes) for FRAPI models
						api.block(SectionPos.sectionRelative(pos.getX()), SectionPos.sectionRelative(pos.getY()), SectionPos.sectionRelative(pos.getZ()), region, pos,
							blockState, blockModelSet.get(blockState), blockState.getSeed(pos));
					} else if (blockState.getRenderShape() == RenderShape.MODEL && ownRenderer != null) {
						ownRenderer.tesselateBlock(ModelBlockRenderer.forceOpaque(cutoutLeaves, blockState) ? opaqueQuadOutput : quadOutput,
							SectionPos.sectionRelative(pos.getX()), SectionPos.sectionRelative(pos.getY()), SectionPos.sectionRelative(pos.getZ()), own, pos,
							blockState, blockModelSet.get(blockState), blockState.getSeed(pos));
					} else if (blockState.getRenderShape() == RenderShape.MODEL) {
						blockRenderer.tesselateBlock(ModelBlockRenderer.forceOpaque(cutoutLeaves, blockState) ? opaqueQuadOutput : quadOutput,
							SectionPos.sectionRelative(pos.getX()), SectionPos.sectionRelative(pos.getY()), SectionPos.sectionRelative(pos.getZ()), level, pos,
							blockState, blockModelSet.get(blockState), blockState.getSeed(pos));
					}
				} catch (Throwable t) {
					CrashReport report = CrashReport.forThrowable(t, "Tesselating block in world");
					CrashReportCategory category = report.addCategory("Block being tesselated");
					CrashReportCategory.populateBlockDetails(category, region, pos, blockState);
					throw new ReportedException(report);
				}
			}
		}
		BlockModelLighter.clearCache();
		if (own != null) own.release();
		// (verify reads it too: our visibility is compared with vanilla's)
		results.visibilitySet = ownVis != null ? ownVis.resolve() : visGraph.resolve();
	}

	private static VertexConsumer translucent(Map<ChunkSectionLayer, BufferBuilder> startedLayers, SectionBufferBuilderPack builders, VertexConsumer[] cache) {
		VertexConsumer c = cache[0];
		if (c == null) {
			BufferBuilder builder = new BufferBuilder(builders.buffer(ChunkSectionLayer.TRANSLUCENT), PrimitiveTopology.QUADS, ChunkSectionLayer.TRANSLUCENT.vertexFormat());
			startedLayers.put(ChunkSectionLayer.TRANSLUCENT, builder);
			cache[0] = c = builder;
		}
		return c;
	}

	private static int lightingMaterial(BlockState state, boolean wetness, int foliage) {
		if (state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE) || state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE))
			return OwnTerrain.GLOSS_ICE;
		if (state.is(Blocks.GLASS) || state.is(Blocks.GLASS_PANE)) return OwnTerrain.GLOSS_CLEAR_GLASS;
		if (state.is(Blocks.TINTED_GLASS) || state.getBlock() instanceof StainedGlassBlock
			|| state.getBlock() instanceof StainedGlassPaneBlock) return OwnTerrain.GLOSS_STAINED_GLASS;
		Integer glow = GlowMaterials.TAGS.get(state.getBlock());
		if (glow != null) return glow;
		if (foliage != 0 || state.is(BlockTags.FLOWERS) || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.CAVE_VINES)
			|| state.is(Blocks.MOSS_CARPET) || state.is(Blocks.PALE_MOSS_CARPET) || state.is(Blocks.HANGING_ROOTS)
			|| state.is(Blocks.WEEPING_VINES) || state.is(Blocks.WEEPING_VINES_PLANT)
			|| state.is(Blocks.TWISTING_VINES) || state.is(Blocks.TWISTING_VINES_PLANT)) {
			return wetness && foliage == 2 ? OwnTerrain.POROUS_FOLIAGE : OwnTerrain.FOLIAGE;
		}
		if (state.getLightEmission() == 0) {
			if (wetness && state.is(BlockTags.DIRT) && !state.is(Blocks.DIRT_PATH)) return OwnTerrain.POROUS_SURFACE;
			return 0;
		}
		if (state.is(Blocks.SOUL_LANTERN) || state.is(Blocks.SOUL_TORCH) || state.is(Blocks.SOUL_WALL_TORCH)
			|| state.is(Blocks.SEA_LANTERN) || state.is(Blocks.SOUL_CAMPFIRE)) return OwnTerrain.CYAN_EMITTER;
		if (state.is(Blocks.END_ROD)) return OwnTerrain.IVORY_EMITTER;
		if (state.is(Blocks.LANTERN) || state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH)
			|| state.is(Blocks.GLOWSTONE) || state.is(Blocks.SHROOMLIGHT) || state.is(Blocks.CAMPFIRE)
			|| state.is(Blocks.JACK_O_LANTERN) || state.is(Blocks.REDSTONE_LAMP) || state.is(Blocks.MAGMA_BLOCK)) {
			return OwnTerrain.WARM_EMITTER;
		}
		return 0;
	}

	// Keep the material in the mesh even when glow is off, so the setting only changes a uniform.
	private static final class GlowMaterials {
		static final java.util.IdentityHashMap<Block, Integer> TAGS = new java.util.IdentityHashMap<>();

		static {
			tag(OwnTerrain.ORE, Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE,
				Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE, Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE,
				Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE, Blocks.COPPER_ORE, Blocks.DEEPSLATE_COPPER_ORE,
				Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE);
			tag(OwnTerrain.NETHER_ORE, Blocks.NETHER_GOLD_ORE, Blocks.NETHER_QUARTZ_ORE);
			tag(OwnTerrain.ANCIENT_DEBRIS, Blocks.ANCIENT_DEBRIS);
			tag(OwnTerrain.VIOLET_EMITTER, Blocks.AMETHYST_CLUSTER, Blocks.SMALL_AMETHYST_BUD, Blocks.MEDIUM_AMETHYST_BUD,
				Blocks.LARGE_AMETHYST_BUD, Blocks.CRYING_OBSIDIAN);
			tag(OwnTerrain.SCULK_EMITTER, Blocks.GLOW_LICHEN, Blocks.SCULK, Blocks.SCULK_VEIN, Blocks.SCULK_SENSOR,
				Blocks.CALIBRATED_SCULK_SENSOR, Blocks.SCULK_SHRIEKER, Blocks.SCULK_CATALYST);
		}

		private static void tag(int material, Block... blocks) {
			for (Block block : blocks) TAGS.put(block, material);
		}
	}

	private static int windKind(BlockState state) {
		if (state.is(BlockTags.LEAVES) || state.is(Blocks.VINE)) return 2;
		if (state.is(Blocks.TALL_GRASS) || state.is(Blocks.LARGE_FERN)) {
			return state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER ? 4 : 1;
		}
		if (state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN) || state.is(BlockTags.SMALL_FLOWERS)) return 3;
		return state.is(BlockTags.CROPS) ? 1 : 0;
	}

	/** Verify mode's sink for translucent fluid vertices (vanilla's own compile has them already). */
	private enum Discard implements VertexConsumer {
		INSTANCE;

		@Override
		public void addVertex(float x, float y, float z, int color, float u, float v, int overlayCoords, int lightCoords, float nx, float ny, float nz) {
		}

		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			return this;
		}

		@Override
		public VertexConsumer setColor(int r, int g, int b, int a) {
			return this;
		}

		@Override
		public VertexConsumer setColor(int color) {
			return this;
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			return this;
		}

		@Override
		public VertexConsumer setUv3(float u, float v) {
			return this;
		}

		@Override
		public VertexConsumer setNormal(float x, float y, float z) {
			return this;
		}

		@Override
		public VertexConsumer setLineWidth(float width) {
			return this;
		}
	}
}
