package vantix.terrain;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DynamicUniforms;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionBuffers;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Util;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;
import vantix.draw.Moving;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

/** Which chunks are drawn, and which sides of them. */
public final class Chunks {
    private Chunks() {}

    /** What the camera sees this frame. */
    public static @Nullable Frustum view;
    /** Where the fog ends: measured all around, and along the ground or up. */
    public static float fogEnd = Float.MAX_VALUE, farEnd = Float.MAX_VALUE;
    /** How many sections were drawn last, for tests. */
    public static int drawn;
    private static final ChunkSectionLayer[] LAYERS = Side.LAYERS;

    public static ChunkSectionsToRender prepare(List<SectionRenderDispatcher.RenderSection> sections, GpuTextureView atlas, Matrix4fc turn, double cx, double cy, double cz) {
        hollow = hollow(cy);
        var draws = new EnumMap<ChunkSectionLayer, List<RenderPass.Draw<GpuBufferSlice[]>>>(ChunkSectionLayer.class);
        for (ChunkSectionLayer layer : LAYERS) draws.put(layer, new ArrayList<>());
        List<DynamicUniforms.ChunkSectionInfo> places = new ArrayList<>();
        Matrix4f turned = new Matrix4f(turn);
        int wide = atlas.getWidth(0), high = atlas.getHeight(0), most = 0;
        long now = Util.getMillis();
        for (int s = 0, n = sections.size(); s < n; s++) {
            var section = sections.get(s);
            SectionMesh mesh = section.getSectionMesh();
            if (!mesh.hasRenderableLayers()) continue;
            BlockPos at = section.getRenderOrigin();
            double x = cx - at.getX(), y = cy - at.getY(), z = cz - at.getZ();
            if (!inSight(at, x, y, z)) continue;
            Region.Kept kept = mesh instanceof Region.Kept k ? k : null;
            if (kept != null && kept.vantix$moving() != null) for (Moving m : kept.vantix$moving()) m.vantix$seen();
            int[][] groups = kept == null ? null : kept.vantix$groups();
            // the groups are what may face anywhere, then down, up, north, south, west and east; models may stick out a block
            int show = 1 | (y < 17 ? 2 : 0) | (y > -1 ? 4 : 0) | (z < 17 ? 8 : 0) | (z > -1 ? 16 : 0) | (x < 17 ? 32 : 0) | (x > -1 ? 64 : 0);
            int place = places.size();
            places.add(new DynamicUniforms.ChunkSectionInfo(turned, at.getX(), at.getY(), at.getZ(), section.getVisibility(now), wide, high));
            for (int l = 0; l < LAYERS.length; l++) {
                SectionBuffers buffers = mesh.getBuffers(LAYERS[l]);
                if (buffers == null) continue;
                var to = draws.get(LAYERS[l]);
                GpuBuffer corners = buffers.getVertexBuffer(), order = buffers.getIndexBuffer();
                int[] ends = groups == null || order != null ? null : groups[l];
                if (ends == null) {
                    if (order == null) most = Math.max(most, buffers.getIndexCount());
                    to.add(draw(corners, order, order == null ? null : buffers.getIndexType(), 0, buffers.getIndexCount(), place));
                    continue;
                }
                int from = 0;
                for (int g = 0, begin = 0; g <= 7; begin = g < 7 ? ends[g] : 0, g++) {
                    if (g < 7 && (show >> g & 1) != 0) continue;
                    if (begin > from) {
                        most = Math.max(most, begin * 6);
                        to.add(draw(corners, null, null, from * 6, (begin - from) * 6, place));
                    }
                    if (g < 7) from = ends[g];
                }
            }
        }
        drawn = places.size();
        return new ChunkSectionsToRender(atlas, draws, most, RenderSystem.getDynamicUniforms().writeChunkSections(places.toArray(new DynamicUniforms.ChunkSectionInfo[0])));
    }

    private static RenderPass.Draw<GpuBufferSlice[]> draw(GpuBuffer corners, @Nullable GpuBuffer order, VertexFormat.@Nullable IndexType kind, int first, int count, int place) {
        return new RenderPass.Draw<>(0, corners, order, kind, first, count, (all, to) -> to.upload("ChunkSection", all[place]));
    }

    /** Whether the sky has its dark lower half, which would show where something that's all fog is left out. */
    private static boolean hollow;

    private static boolean hollow(double eye) {
        ClientLevel level = Minecraft.getInstance().level;
        return level != null && level.dimensionType().skybox() == DimensionType.Skybox.OVERWORLD && eye < level.getLevelData().getHorizonHeight(level) + 2;
    }

    /**
     * The game keeps a list of sections that's a bit wider than the view, so it doesn't have to be made again with each
     * step. The ones off the screen and behind the fog are left out here. Models may stick out of theirs by a block.
     */
    private static boolean inSight(BlockPos at, double x, double y, double z) {
        double dx = Math.max(0, Math.max(-1 - x, x - 17)), dy = Math.max(0, Math.max(-1 - y, y - 17)), dz = Math.max(0, Math.max(-1 - z, z - 17));
        double flat = dx * dx + dz * dz;
        if (FogRenderer.fogEnabled && (flat + dy * dy > (double) fogEnd * fogEnd || !hollow && Math.max(flat, dy * dy) > (double) farEnd * farEnd)) return false;
        return view == null || view.isVisible(new AABB(at.getX() - 1, at.getY() - 1, at.getZ() - 1, at.getX() + 17, at.getY() + 17, at.getZ() + 17));
    }
}
