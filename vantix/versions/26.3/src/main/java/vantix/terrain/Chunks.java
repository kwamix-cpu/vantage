package vantix.terrain;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DynamicGpuData.IndexedDraw;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionMesh;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.AABB;
import vantix.draw.Moving;
import vantix.look.Fogs;

import java.util.List;

/** Which chunks are drawn, and which sides of them. */
public final class Chunks {
    private Chunks() {}

    /** How many sections were drawn last, for tests. */
    public static int drawn;
    private static final Look LOOK = new Look();
    private static final ObjectArrayList<SectionRenderDispatcher.RenderSection> SEEN = new ObjectArrayList<>();

    /** Those with something in them that are on the screen. */
    public static ObjectArrayList<SectionRenderDispatcher.RenderSection> inSight(ObjectArrayList<SectionRenderDispatcher.RenderSection> all, CameraRenderState seen) {
        SEEN.clear();
        hollow = hollow(seen.pos.y);
        fogged = FogRenderer.fogEnabled && !Fogs.flat();
        LOOK.search(Minecraft.getInstance().levelRenderer.viewArea(), seen.pos, seen.viewRotationMatrix, seen.smartCull && !seen.isFrustumCaptured, at -> inSight(at, seen));
        for (int i = 0, n = all.size(); i < n; i++) {
            var section = all.get(i);
            SectionMesh mesh = section.getSectionMesh();
            if (!mesh.hasRenderableLayers() || !LOOK.sees(section) || !inSight(section.getRenderOrigin(), seen)) continue;
            if (mesh instanceof Region.Kept kept && kept.vantix$moving() != null) for (Moving m : kept.vantix$moving()) m.vantix$seen();
            SEEN.add(section);
        }
        drawn = SEEN.size();
        return SEEN;
    }

    /** Whether the sky has its dark lower half, which would show where something that's all fog is left out. */
    private static boolean hollow;
    /** Whether fog hides what's farther away than it ends. Flat fog lets you see farther at the sides. */
    private static boolean fogged;

    private static boolean hollow(double eye) {
        ClientLevel level = Minecraft.getInstance().level;
        return level != null && level.dimensionType().skybox() == DimensionType.Skybox.OVERWORLD && eye < level.getLevelData().getHorizonHeight(level) + 2;
    }

    /**
     * The game keeps a list of sections that's a bit wider than the view, so it doesn't have to be made again with each
     * step. The ones off the screen and behind the fog are left out here. Models may stick out of theirs by a block.
     */
    private static boolean inSight(BlockPos at, CameraRenderState seen) {
        double x = at.getX() - seen.pos.x, y = at.getY() - seen.pos.y, z = at.getZ() - seen.pos.z;
        double dx = Math.max(0, Math.max(x - 1, -x - 17)), dy = Math.max(0, Math.max(y - 1, -y - 17)), dz = Math.max(0, Math.max(z - 1, -z - 17));
        double flat = dx * dx + dz * dz, end = seen.fogData.environmentalEnd, far = seen.fogData.renderDistanceEnd;
        if (fogged && (flat + dy * dy > end * end || !hollow && Math.max(flat, dy * dy) > far * far)) return false;
        return seen.isFrustumCaptured || seen.cullFrustum.isVisible(new AABB(at.getX() - 1, at.getY() - 1, at.getZ() - 1, at.getX() + 17, at.getY() + 17, at.getZ() + 17));
    }

    /**
     * Adds the parts of a section that can be seen from the camera in place of all of it. The groups are what may face
     * anywhere, then down, up, north, south, west and east. False when that isn't known.
     */
    public static boolean facing(List<Object> to, IndexedDraw all, SectionRenderDispatcher.RenderSection section, SectionMesh mesh, ChunkSectionLayer layer, CameraRenderState seen) {
        int[][] groups = mesh instanceof Region.Kept kept ? kept.vantix$groups() : null;
        int[] ends = groups == null ? null : groups[layer.ordinal()];
        if (ends == null || mesh.getSectionDraw(layer).hasCustomIndexBuffer()) return false;
        BlockPos at = section.getRenderOrigin();
        double x = seen.pos.x - at.getX(), y = seen.pos.y - at.getY(), z = seen.pos.z - at.getZ();
        int show = 1 | (y < 17 ? 2 : 0) | (y > -1 ? 4 : 0) | (z < 17 ? 8 : 0) | (z > -1 ? 16 : 0) | (x < 17 ? 32 : 0) | (x > -1 ? 64 : 0);
        int from = 0;
        for (int g = 0, begin = 0; g <= 7; begin = g < 7 ? ends[g] : 0, g++) {
            if (g < 7 && (show >> g & 1) != 0) continue;
            if (begin > from) to.add(new IndexedDraw((begin - from) * 6, all.instanceCount(), all.firstIndex(), all.baseVertex() + from * 4, all.baseInstance()));
            if (g < 7) from = ends[g];
        }
        return true;
    }
}
