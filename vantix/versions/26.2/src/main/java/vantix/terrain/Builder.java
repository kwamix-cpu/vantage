package vantix.terrain;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableMesh;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadView;
import net.fabricmc.fabric.api.util.TriState;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.ReportedException;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.renderer.block.dispatch.WeightedVariants;
import net.minecraft.client.renderer.block.dispatch.multipart.MultiPartModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.system.MemoryUtil;
import vantix.draw.Corners;

import java.util.ArrayList;
import java.util.List;

/** Turns the blocks of a section into triangles (2.0.0-beta.6). Each thread that does it has its own. */
public final class Builder {
    private static final ThreadLocal<Builder> MINE = ThreadLocal.withInitial(Builder::new);
    private static final Direction[] ALL = Direction.values();
    private static final int STRIDE = 28;

    private final Around around = new Around();
    private final Light light = new Light();
    private final Sight sight = new Sight();
    private final RandomSource random = RandomSource.createThreadLocalInstance(0);
    private final List<BlockStateModelPart> parts = new ArrayList<>();
    private final BufferBuilder[] layers = new BufferBuilder[Side.LAYERS.length];
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private final MutableMesh mesh = Renderer.get().mutableMesh();
    private final Side loose = new Side();

    private SectionBufferBuilderPack memory;
    private BlockColors colors;
    private CardinalLighting sides;
    private BlockState state;
    private int at, shown, asked, tinted, tint;
    private float x, y, z;
    private boolean smooth, opaque;

    public static SectionCompiler.Results build(SectionPos section, RenderSectionRegion region, VertexSorting sorting, SectionBufferBuilderPack memory,
                                                boolean smooth, boolean cutoutLeaves, BlockStateModelSet models, FluidStateModelSet fluids, BlockColors colors) {
        return MINE.get().make(section, region, sorting, memory, smooth, cutoutLeaves, models, fluids, colors);
    }

    private SectionCompiler.Results make(SectionPos section, RenderSectionRegion region, VertexSorting sorting, SectionBufferBuilderPack memory,
                                         boolean smooth, boolean cutoutLeaves, BlockStateModelSet models, FluidStateModelSet fluids, BlockColors colors) {
        SectionCompiler.Results out = new SectionCompiler.Results();
        sight.start();
        if (!around.start(region, section)) {
            out.visibilitySet = sight.end();
            return out;
        }
        this.memory = memory;
        this.colors = colors;
        sides = region.cardinalLighting();
        FluidRenderer fluid = null;
        int x0 = section.minBlockX(), y0 = section.minBlockY(), z0 = section.minBlockZ();
        try {
            for (int bz = 0; bz < 16; bz++) for (int by = 0; by < 16; by++) {
                int i = Around.at(0, by, bz);
                for (int bx = 0; bx < 16; bx++, i++) {
                    int facts = around.facts(i);
                    if ((facts & (Facts.SOLID | Facts.ENTITY | Facts.FLUID | Facts.MODEL)) == 0) continue;
                    if ((facts & Facts.SOLID) != 0) {
                        sight.solid(bx, by, bz);
                        if ((facts & (Facts.ENTITY | Facts.FLUID)) == 0 && buried(i, Facts.SOLID)) continue;
                    }
                    BlockState s = around.state(i);
                    pos.set(x0 + bx, y0 + by, z0 + bz);
                    try {
                        if ((facts & Facts.ENTITY) != 0) {
                            var entity = region.getBlockEntity(pos);
                            if (entity != null) out.blockEntities.add(entity);
                        }
                        if ((facts & Facts.FLUID) != 0 && !(buried(i, Facts.FLUID) && deep(i, s))) {
                            if (fluid == null) fluid = new FluidRenderer(fluids);
                            fluid.tesselate(region, pos, layer -> layer(layer.ordinal()), s, s.getFluidState());
                        }
                        if ((facts & Facts.MODEL) == 0) continue;
                        state = s;
                        at = i;
                        shown = asked = 0;
                        tinted = -1;
                        x = bx;
                        y = by;
                        z = bz;
                        if (s.hasOffsetFunction()) {
                            Vec3 o = s.getOffset(pos);
                            x += (float) o.x;
                            y += (float) o.y;
                            z += (float) o.z;
                        }
                        this.smooth = smooth && (facts >> Facts.GLOW & 15) == 0;
                        opaque = !cutoutLeaves && (facts & Facts.LEAVES) != 0;
                        block(models.get(s));
                    } catch (Throwable t) {
                        CrashReport report = CrashReport.forThrowable(t, "Tesselating block in world");
                        CrashReportCategory.populateBlockDetails(report.addCategory("Block being tesselated"), region, pos, s);
                        throw new ReportedException(report);
                    }
                }
            }
            for (int i = 0; i < layers.length; i++) {
                if (layers[i] == null) continue;
                MeshData built = layers[i].build();
                if (built == null) continue;
                ChunkSectionLayer layer = Side.LAYERS[i];
                if (layer == ChunkSectionLayer.TRANSLUCENT) out.transparencyState = built.sortQuads(memory.buffer(layer), sorting);
                out.renderedLayers.put(layer, built);
            }
        } finally {
            java.util.Arrays.fill(layers, null);
            this.memory = null;
            around.end();
        }
        out.visibilitySet = sight.end();
        return out;
    }

    /** Whether there's something of a kind on all sides: full blocks around most of what's under ground, water in the sea. */
    private boolean buried(int i, int what) {
        Around w = around;
        return (w.facts(i - Around.UP) & w.facts(i + Around.UP) & w.facts(i - Around.SOUTH) & w.facts(i + Around.SOUTH) & w.facts(i - 1) & w.facts(i + 1) & what) != 0;
    }

    private boolean deep(int i, BlockState s) {
        var type = s.getFluidState().getType();
        for (int step : Around.STEP) if (!around.state(i + step).getFluidState().getType().isSame(type)) return false;
        return true;
    }

    private void block(BlockStateModel model) {
        if (!(model instanceof SingleVariant || model instanceof WeightedVariants || model instanceof MultiPartModel)) {
            other(model);
            return;
        }
        if (!(model instanceof SingleVariant)) random.setSeed(state.getSeed(pos));
        model.collectParts(random, parts);
        try {
            for (int p = 0; p < parts.size(); p++) {
                Part part = Part.of(parts.get(p));
                if (p == 0) smooth &= part.smooth;
                for (int d = 0; d < 6; d++) {
                    Side[] faces = part.sides[d];
                    if (faces.length == 0 || !shown(d)) continue;
                    for (Side f : faces) {
                        if (smooth) light.smooth(around, at, state, f, sides);
                        else light.plain(f, around.light(at + Around.STEP[d], at), sides);
                        put(f);
                    }
                }
                for (Side f : part.sides[6]) {
                    if (smooth) light.smooth(around, at, state, f, sides);
                    else light.plain(f, inside(f), sides);
                    put(f);
                }
            }
        } finally {
            parts.clear();
        }
    }

    private int inside(Side f) { return around.light(f.edge || f.flat && state.isCollisionShapeFullBlock(around.region, pos) ? at + Around.STEP[f.face] : at, at); }

    private boolean shown(int d) {
        int bit = 1 << d;
        if ((asked & bit) == 0) {
            asked |= bit;
            int next = at + Around.STEP[d];
            if ((around.facts(next) >> Facts.COVERS + (d ^ 1) & 1) == 0 && Block.shouldRenderFace(state, around.state(next), ALL[d])) shown |= bit;
        }
        return (shown & bit) != 0;
    }

    private void put(Side f) {
        int c = -1;
        if (f.tint != -1) {
            if (tinted != f.tint) {
                tint = tint(f.tint);
                tinted = f.tint;
            }
            c = tint;
        }
        long p = ((Corners) layer(opaque ? ChunkSectionLayer.SOLID.ordinal() : f.layer)).vantix$room(4);
        for (int i = 0; i < 4; i++, p += STRIDE) {
            int color = light.color[i];
            if (c != -1) color = ARGB.multiply(color, c);
            if (f.colors != null) color = ARGB.multiply(color, f.colors[i]);
            MemoryUtil.memPutFloat(p, f.at[i * 3] + x);
            MemoryUtil.memPutFloat(p + 4, f.at[i * 3 + 1] + y);
            MemoryUtil.memPutFloat(p + 8, f.at[i * 3 + 2] + z);
            MemoryUtil.memPutInt(p + 12, color & 0xFF00FF00 | color >> 16 & 0xFF | (color & 0xFF) << 16);
            MemoryUtil.memPutFloat(p + 16, f.uv[i * 2]);
            MemoryUtil.memPutFloat(p + 20, f.uv[i * 2 + 1]);
            MemoryUtil.memPutInt(p + 24, f.emissive ? LightCoordsUtil.FULL_BRIGHT : f.glow == 0 ? light.light[i] : LightCoordsUtil.lightCoordsWithEmission(light.light[i], f.glow));
        }
    }

    private int tint(int which) {
        var source = colors.getTintSource(state, which);
        if (source != null) return source.colorInWorld(state, around.region, pos);
        var factory = colors.getTintSources(state).isEmpty() ? BlockColorRegistry.getFactory(state) : null;
        if (factory == null) return -1;
        IntArrayList given = new IntArrayList();
        factory.collect(state, around.region, pos, given);
        return which < given.size() ? given.getInt(which) : -1;
    }

    private BufferBuilder layer(int i) {
        BufferBuilder b = layers[i];
        if (b == null) layers[i] = b = new BufferBuilder(memory.buffer(Side.LAYERS[i]), PrimitiveTopology.QUADS, Side.LAYERS[i].vertexFormat());
        return b;
    }

    // models other mods make, which write their faces themselves

    private void other(BlockStateModel model) {
        random.setSeed(state.getSeed(pos));
        model.emitQuads(mesh.emitter(), around.region, pos, state, random, d -> d != null && !shown(d.ordinal()));
        mesh.forEach(this::loose);
        mesh.clear();
    }

    private void loose(QuadView q) {
        Side f = loose;
        for (int i = 0; i < 4; i++) {
            f.at[i * 3] = q.x(i);
            f.at[i * 3 + 1] = q.y(i);
            f.at[i * 3 + 2] = q.z(i);
            f.uv[i * 2] = q.u(i);
            f.uv[i * 2 + 1] = q.v(i);
        }
        if (f.colors == null) {
            f.colors = new int[4];
            f.lights = new int[4];
        }
        for (int i = 0; i < 4; i++) f.colors[i] = q.color(i);
        f.face = q.lightFace().ordinal();
        f.tint = q.tintIndex();
        f.layer = q.chunkLayer().ordinal();
        f.shade = q.diffuseShade();
        f.emissive = q.emissive();
        f.measure();
        TriState ao = q.ambientOcclusion();
        if (ao == TriState.DEFAULT ? smooth : ao.get() && net.minecraft.client.Minecraft.getInstance().options.ambientOcclusion().get()) light.smooth(around, at, state, f, sides);
        else light.plain(f, q.cullFace() == null ? inside(f) : around.light(at + Around.STEP[q.cullFace().ordinal()], at), sides);
        for (int i = 0; i < 4; i++) light.light[i] = brighter(light.light[i], q.lightmap(i));
        put(f);
    }

    private static int brighter(int a, int b) { return Math.max(a & 0xFFFF, b & 0xFFFF) | Math.max(a & 0xFFFF0000, b & 0xFFFF0000); }
}
