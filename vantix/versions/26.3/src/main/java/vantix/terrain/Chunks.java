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
import vantix.draw.Moving;
import vantix.look.Fogs;

import java.util.List;

/** Which chunks are drawn, and which sides of them. */
public final class Chunks {
    private Chunks() {}

    /** How many sections were drawn last, for tests. */
    public static int drawn;
    private static final Look LOOK = new Look();
    private static final View VIEW = new View();
    /** Whether everything is taken to be on the screen. */
    private static boolean whole;
    private static final Nearest CLEAR = new Nearest(9);
    private static final ObjectArrayList<SectionRenderDispatcher.RenderSection> SEEN = new ObjectArrayList<>();

    /** Those with something in them that are on the screen. */
    public static ObjectArrayList<SectionRenderDispatcher.RenderSection> inSight(ObjectArrayList<SectionRenderDispatcher.RenderSection> all, CameraRenderState seen) {
        SEEN.clear();
        hollow = hollow(seen.pos.y);
        fogged = FogRenderer.fogEnabled && !Fogs.flat();
        CLEAR.start(seen.pos);
        whole = seen.isFrustumCaptured;
        if (!whole) VIEW.set(seen.cullFrustum);
        boolean walls = seen.smartCull && !whole;
        Behind.frame(seen.pos, walls);
        LOOK.search(Minecraft.getInstance().levelRenderer.viewArea(), seen.pos, seen.viewRotationMatrix, walls, at -> inSight(at, seen));
        Seen.changed(Minecraft.getInstance().levelRenderer.viewArea(), all, LOOK);
        Behind.ask(all, LOOK, seen.pos);
        for (int i = 0, n = all.size(); i < n; i++) {
            var section = all.get(i);
            SectionMesh mesh = section.getSectionMesh();
            if (!mesh.hasRenderableLayers() || !LOOK.sees(section) || !inSight(section.getRenderOrigin(), seen)) continue;
            Region.Kept kept = mesh instanceof Region.Kept k ? k : null;
            if (kept != null && Behind.hides(kept)) continue;
            if (kept != null && kept.vantix$moving() != null) for (Moving m : kept.vantix$moving()) m.vantix$seen();
            // nearest first for the others too, so that less gets drawn that's then covered
            var water = mesh.getSectionDraw(ChunkSectionLayer.TRANSLUCENT);
            CLEAR.add(i, section.getRenderOrigin(), water != null && water.hasCustomIndexBuffer());
        }
        for (int i = 0, n = CLEAR.sort(); i < n; i++) SEEN.add(all.get(CLEAR.get(i)));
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
        return whole || VIEW.sees(at);
    }

    /**
     * Adds the parts of a section that can be seen from the camera in place of all of it. False when those
     * aren't known.
     */
    public static boolean facing(List<Object> to, IndexedDraw all, SectionRenderDispatcher.RenderSection section, SectionMesh mesh, ChunkSectionLayer layer, CameraRenderState seen) {
        int[][] groups = mesh instanceof Region.Kept kept ? kept.vantix$groups() : null;
        int[] ends = groups == null ? null : groups[layer.ordinal()];
        if (ends == null || mesh.getSectionDraw(layer).hasCustomIndexBuffer()) return false;
        BlockPos at = section.getRenderOrigin();
        Facing.pieces(ends, seen.pos.x - at.getX(), seen.pos.y - at.getY(), seen.pos.z - at.getZ(), (from, end) ->
                to.add(new IndexedDraw((end - from) * 6, all.instanceCount(), all.firstIndex(), all.baseVertex() + from * 4, all.baseInstance())));
        return true;
    }
}
