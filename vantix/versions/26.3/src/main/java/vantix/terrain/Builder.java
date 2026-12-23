package vantix.terrain;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableMesh;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadView;
import net.fabricmc.fabric.api.client.renderer.v1.sprite.SpriteFinder;
import net.fabricmc.fabric.api.util.TriState;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.ReportedException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.FluidModel;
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
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.data.AtlasIds;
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
import vantix.draw.Moving;

import java.util.ArrayList;
import java.util.List;

/** Turns the blocks of a section into triangles (2.0.0-beta.6). Each thread that does it has its own. */
public final class Builder {
    private static final ThreadLocal<Builder> MINE = ThreadLocal.withInitial(Builder::new);
    private static final Direction[] ALL = Direction.values();
    private static final int STRIDE = Pile.STRIDE, GROUPS = 7, QUAD = STRIDE * 4;

    private final Around around = new Around();
    private final Light light = new Light();
    private final Sight sight = new Sight();
    private final RandomSource random = RandomSource.createThreadLocalInstance(0);
    private final List<BlockStateModelPart> parts = new ArrayList<>();
    /** For each layer what faces anywhere, then what faces each side. */
    private final Pile[] piles = new Pile[Side.LAYERS.length * GROUPS];
    /** What the fluids wrote for each layer, before it goes there. */
    private final Pile[] fluid = new Pile[Side.LAYERS.length];
    /** Where the quads of each group lie, while they're all in one plane. */
    private final float[] planes = new float[GROUPS];
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private final MutableMesh mesh = Renderer.get().mutableMesh();
    private final Side loose = new Side();
    private final List<Moving> moving = new ArrayList<>();
    private SpriteFinder finder;

    {
        for (int i = 0; i < piles.length; i++) piles[i] = new Pile();
        for (int i = 0; i < fluid.length; i++) fluid[i] = new Pile();
    }

    private BlockColors colors;
    private CardinalLighting sides;
    private BlockState state;
    private int at, shown, asked, tinted, tint;
    private float x, y, z;
    /** Where the section is in its region. */
    private float px, py, pz;
    private boolean smooth, opaque, plain;

    public static SectionCompiler.Results build(SectionPos section, RenderSectionRegion region, VertexSorting sorting, SectionBufferBuilderPack memory,
                                                boolean smooth, boolean cutoutLeaves, BlockStateModelSet models, FluidStateModelSet fluids, BlockColors colors) {
        return MINE.get().make(section, region, sorting, memory, smooth, cutoutLeaves, models, fluids, colors);
    }

    private SectionCompiler.Results make(SectionPos section, RenderSectionRegion region, VertexSorting sorting, SectionBufferBuilderPack memory,
                                         boolean smooth, boolean cutoutLeaves, BlockStateModelSet models, FluidStateModelSet fluids, BlockColors colors) {
        SectionCompiler.Results out = new SectionCompiler.Results();
        sight.start();
        if (!around.start(region, section)) {
            out.visibilitySet = sight.end((ax, ay, az) -> false);
            return out;
        }
        boolean plain = Switch.plain;
        px = plain ? 0 : section.minBlockX() & Region.MASK;
        py = plain ? 0 : section.minBlockY() & Region.MASK;
        pz = plain ? 0 : section.minBlockZ() & Region.MASK;
        for (Pile p : piles) p.used = 0;
        for (Pile p : fluid) {
            p.used = 0;
            p.x = px;
            p.y = py;
            p.z = pz;
        }
        this.plain = plain;
        this.colors = colors;
        sides = region.cardinalLighting();
        FluidRenderer pouring = null;
        FluidModel looked = null;
        moving.clear();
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
                            if (pouring == null) pouring = new FluidRenderer(fluids);
                            FluidModel looks = fluids.get(s.getFluidState());
                            if (looks != looked) moves(looked = looks);
                            pouring.tesselate(region, pos, layer -> fluid[layer.ordinal()], s, s.getFluidState());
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
            int[][] groups = new int[Side.LAYERS.length][];
            for (int l = 0; l < groups.length; l++) {
                boolean clear = Side.LAYERS[l] == ChunkSectionLayer.TRANSLUCENT;
                pour(l);
                boolean sort = clear && (plain || tangled(l));
                int bytes = 0;
                int[] ends = new int[GROUPS];
                for (int g = 0; g < GROUPS; g++) {
                    bytes += piles[l * GROUPS + Facing.ORDER[g]].used;
                    ends[g] = bytes / (STRIDE * 4);
                }
                if (bytes == 0) continue;
                ChunkSectionLayer layer = Side.LAYERS[l];
                BufferBuilder all = new BufferBuilder(memory.buffer(layer), PrimitiveTopology.QUADS, layer.vertexFormat());
                long to = ((Corners) all).vantix$room(bytes / STRIDE);
                for (int g = 0; g < GROUPS; g++) {
                    Pile p = piles[l * GROUPS + Facing.ORDER[g]];
                    if (p.used > 0) MemoryUtil.memCopy(p.start(), to, p.used);
                    to += p.used;
                }
                MeshData built = all.build();
                if (built == null) continue;
                if (sort) out.transparencyState = built.sortQuads(memory.buffer(layer), sorting);
                else groups[l] = ends;
                out.renderedLayers.put(layer, built);
            }
            if (!moving.isEmpty()) ((Region.Kept) (Object) out).vantix$moving(moving.toArray(new Moving[0]));
            if (!plain) ((Region.Kept) (Object) out).vantix$groups(groups);
            Walls walls = sight.end((ax, ay, az) -> (around.facts(Around.at(ax, ay, az)) & Facts.SOLID) != 0);
            // the fluids are in with the rest by now
            for (Pile p : piles) for (long q = p.start(), end = q + p.used; q < end; q += STRIDE)
                walls.corner(MemoryUtil.memGetFloat(q) - px, MemoryUtil.memGetFloat(q + 4) - py, MemoryUtil.memGetFloat(q + 8) - pz);
            out.visibilitySet = walls;
        } finally {
            around.end();
            finder = null;
        }
        return out;
    }

    /** Puts what the fluids wrote in with the rest, by the side each faces. */
    private void pour(int layer) {
        Pile from = fluid[layer];
        for (int at = 0; at < from.used; at += QUAD) {
            int group = plain ? 0 : group(from.start() + at);
            long to = piles[layer * GROUPS + group].room(QUAD);
            MemoryUtil.memCopy(from.start() + at, to, QUAD);
        }
    }

    private static float at(long quad, int corner, int axis) { return MemoryUtil.memGetFloat(quad + corner * STRIDE + axis * 4L); }

    private static int group(long q) {
        for (int axis = 0; axis < 3; axis++) {
            float p = at(q, 0, axis);
            if (at(q, 1, axis) != p || at(q, 2, axis) != p || at(q, 3, axis) != p) continue;
            int a = (axis + 1) % 3, b = (axis + 2) % 3;
            float turn = (at(q, 2, a) - at(q, 0, a)) * (at(q, 3, b) - at(q, 1, b)) - (at(q, 2, b) - at(q, 0, b)) * (at(q, 3, a) - at(q, 1, a));
            if (Math.abs(turn) < 1e-6f) return 0;
            // x is west and east, the last two; y is down and up, the first
            return (axis == 0 ? 5 : axis == 1 ? 1 : 3) + (turn > 0 ? 1 : 0);
        }
        return 0;
    }

    /**
     * Whether glass and water have to be sorted. Not when they can't be behind each other: faces that look the same way
     * lie in one plane, and either there's nothing but up and down (or another two opposites) or everything is on the
     * outside of what they surround. The surface of the sea is like that.
     */
    private boolean tangled(int layer) {
        int first = layer * GROUPS, axes = 0;
        if (piles[first].used > 0) return true;
        float[] ends = {1e9f, -1e9f, 1e9f, -1e9f, 1e9f, -1e9f};
        for (int g = 1; g < GROUPS; g++) {
            Pile p = piles[first + g];
            if (p.used == 0) continue;
            int axis = g < 3 ? 1 : g < 5 ? 2 : 0;
            axes |= 1 << axis;
            float plane = planes[g] = at(p.start(), 0, axis);
            for (int at = 0; at < p.used; at += QUAD) {
                if (at(p.start() + at, 0, axis) != plane) return true;
                for (int c = 0; c < 4; c++) for (int a = 0; a < 3; a++) {
                    float v = at(p.start() + at, c, a);
                    ends[a * 2] = Math.min(ends[a * 2], v);
                    ends[a * 2 + 1] = Math.max(ends[a * 2 + 1], v);
                }
            }
        }
        if (Integer.bitCount(axes) <= 1) return false;
        for (int g = 1; g < GROUPS; g++) if (piles[first + g].used > 0 && planes[g] != ends[(g < 3 ? 2 : g < 5 ? 4 : 0) + (g - 1 & 1)]) return true;
        return false;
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

    private void moves(FluidModel fluid) {
        for (var m : new Material.Baked[]{fluid.stillMaterial(), fluid.flowingMaterial(), fluid.overlayMaterial()}) if (m != null && m.sprite().contents().isAnimated()) moves((Moving) m.sprite().contents());
    }

    private void moves(Moving m) { if (!moving.contains(m)) moving.add(m); }

    private void put(Side f) {
        if (f.moving != null) moves(f.moving);
        int c = -1;
        if (f.tint != -1) {
            if (tinted != f.tint) {
                tint = tint(f.tint);
                tinted = f.tint;
            }
            c = tint;
        }
        int layer = opaque ? ChunkSectionLayer.SOLID.ordinal() : f.layer;
        Pile pile = piles[layer * GROUPS + (plain ? 0 : f.group)];
        float x = this.x + px, y = this.y + py, z = this.z + pz;
        long p = pile.room(STRIDE * 4);
        for (int i = 0; i < 4; i++, p += STRIDE) {
            int color = light.color[i];
            if (c != -1) color = ARGB.multiply(color, c);
            if (f.colors != null) color = ARGB.multiply(color, f.colors[i]);
            MemoryUtil.memPutFloat(p, f.at[i * 3] + x);
            MemoryUtil.memPutFloat(p + 4, f.at[i * 3 + 1] + y);
            MemoryUtil.memPutFloat(p + 8, f.at[i * 3 + 2] + z);
            MemoryUtil.memPutInt(p + 12, Pile.swap(color));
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

    // models other mods make, which write their faces themselves

    private void other(BlockStateModel model) {
        if (finder == null) finder = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).spriteFinder();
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
        f.shade = q.shadeDirectionOverride() == null ? f.face : q.shadeDirectionOverride().ordinal();
        f.emissive = q.emissive();
        var sprite = finder.find(q);
        f.moving = sprite != null && sprite.contents().isAnimated() ? (Moving) sprite.contents() : null;
        f.measure();
        TriState ao = q.ambientOcclusion();
        if (ao == TriState.DEFAULT ? smooth : ao.get() && Minecraft.getInstance().options.ambientOcclusion().get()) light.smooth(around, at, state, f, sides);
        else light.plain(f, q.cullFace() == null ? inside(f) : around.light(at + Around.STEP[q.cullFace().ordinal()], at), sides);
        for (int i = 0; i < 4; i++) light.light[i] = brighter(light.light[i], q.lightmap(i));
        put(f);
    }

    private static int brighter(int a, int b) { return Math.max(a & 0xFFFF, b & 0xFFFF) | Math.max(a & 0xFFFF0000, b & 0xFFFF0000); }
}
