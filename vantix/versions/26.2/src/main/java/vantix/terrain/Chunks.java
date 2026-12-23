package vantix.terrain;

import com.mojang.blaze3d.IndexType;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.DeviceInfo;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DynamicUniforms;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Util;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryUtil;

import vantix.draw.Moving;
import vantix.look.Fogs;

import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Draws the chunks: those of a region together, and of each only the sides that can face the camera.
 */
public final class Chunks {
    /** What of this goes along with what the game hands from one place to the next. */
    public interface Carrier {
        void vantix$chunks(Chunks chunks);
    }

    /** One call: everything with the same buffers and the same start. */
    private static final class Call {
        GpuBuffer corners, order;
        IndexType kind;
        int place, x, y, z, count;
        int[] first = new int[64], many = new int[64], start = new int[64];

        void add(int first, int many, int start) {
            if (count == this.many.length) {
                this.first = java.util.Arrays.copyOf(this.first, count * 2);
                this.many = java.util.Arrays.copyOf(this.many, count * 2);
                this.start = java.util.Arrays.copyOf(this.start, count * 2);
            }
            this.first[count] = first;
            this.many[count] = many;
            this.start[count++] = start;
        }
    }

    private static final int TRANSLUCENT = ChunkSectionLayer.TRANSLUCENT.ordinal();
    private static final ChunkSectionLayer[] LAYERS = Side.LAYERS;

    private final List<List<Call>> calls = new ArrayList<>();
    private final List<Call> spare = new ArrayList<>();
    private final Call[] last = new Call[LAYERS.length];
    private final List<DynamicUniforms.ChunkSectionInfo> places = new ArrayList<>();
    private GpuBufferSlice[] uniforms;
    private int most;
    private IntBuffer numbers = MemoryUtil.memAllocInt(4096);
    private PointerBuffer firsts = MemoryUtil.memAllocPointer(1024);
    private Matrix4f view;
    private int wide, high;
    /** How many sections were drawn last, for tests and the debug screen. */
    public static int drawn;
    private static final Look LOOK = new Look();

    public Chunks() { for (int i = 0; i < LAYERS.length; i++) calls.add(new ArrayList<>()); }

    public ChunkSectionsToRender prepare(List<SectionRenderDispatcher.RenderSection> sections, SectionRenderDispatcher from, TextureManager textures, Matrix4fc view, CameraRenderState seen) {
        for (List<Call> l : calls) {
            for (Call c : l) c.corners = c.order = null;
            spare.addAll(l);
            l.clear();
        }
        java.util.Arrays.fill(last, null);
        places.clear();
        most = 0;
        this.view = new Matrix4f(view);
        GpuTextureView atlas = textures.getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView();
        wide = atlas.getWidth(0);
        high = atlas.getHeight(0);
        Vec3 camera = seen.pos;
        hollow = hollow(camera.y);
        fogged = FogRenderer.fogEnabled && !Fogs.flat();
        long now = Util.getMillis();
        drawn = 0;
        LOOK.search(Minecraft.getInstance().levelRenderer.viewArea(), camera, view, seen.smartCull && !seen.isFrustumCaptured, at -> inSight(at, seen));
        from.lock();
        try {
            for (int i = 0, n = sections.size(); i < n; i++) {
                var section = sections.get(i);
                SectionMesh mesh = section.getSectionMesh();
                if (mesh instanceof Region.Kept kept && mesh.hasRenderableLayers() && LOOK.sees(section) && inSight(section.getRenderOrigin(), seen)) add(section, mesh, kept, from, camera, now);
            }
        } finally {
            from.unlock();
        }
        uniforms = RenderSystem.getDynamicUniforms().writeChunkSections(places.toArray(new DynamicUniforms.ChunkSectionInfo[0]));
        var none = new EnumMap<ChunkSectionLayer, Int2ObjectOpenHashMap<List<RenderPass.Draw<GpuBufferSlice[]>>>>(ChunkSectionLayer.class);
        for (ChunkSectionLayer layer : LAYERS) none.put(layer, new Int2ObjectOpenHashMap<>());
        ChunkSectionsToRender out = new ChunkSectionsToRender(atlas, none, most, uniforms);
        ((Carrier) (Object) out).vantix$chunks(this);
        return out;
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

    private void add(SectionRenderDispatcher.RenderSection section, SectionMesh mesh, Region.Kept kept, SectionRenderDispatcher from, Vec3 camera, long now) {
        BlockPos at = section.getRenderOrigin();
        drawn++;
        if (kept.vantix$moving() != null) for (Moving m : kept.vantix$moving()) m.vantix$seen();
        int[][] groups = kept.vantix$groups();
        int mask = groups == null ? -1 : ~Region.MASK, x = at.getX() & mask, y = at.getY() & mask, z = at.getZ() & mask;
        float shown = section.getVisibility(now);
        // still fading in, or built by the game: on its own
        boolean alone = shown < 1 || groups == null;
        int place = -1;
        for (int l = 0; l < LAYERS.length; l++) {
            SectionMesh.SectionDraw draw = mesh.getSectionDraw(LAYERS[l]);
            if (draw == null) continue;
            GpuBuffer corners = kept.vantix$buffers()[l], order = null;
            IndexType kind = null;
            int first = 0;
            if (corners == null || draw.hasCustomIndexBuffer()) {
                var slice = from.getRenderSectionSlice(mesh, LAYERS[l]);
                if (slice == null || draw.hasCustomIndexBuffer() && slice.indexBuffer() == null) continue;
                kept.vantix$buffers()[l] = corners = slice.vertexBuffer();
                kept.vantix$starts()[l] = (int) (slice.vertexBufferOffset() / Pile.STRIDE);
                if (draw.hasCustomIndexBuffer()) {
                    order = slice.indexBuffer();
                    kind = draw.indexType();
                    first = (int) (slice.indexBufferOffset() / kind.bytes);
                }
            }
            Call c = alone ? null : find(l, x, y, z, corners, order, kind);
            if (c == null) {
                c = spare.isEmpty() ? new Call() : spare.removeLast();
                c.count = 0;
                c.corners = corners;
                c.order = order;
                c.kind = kind;
                c.x = x;
                c.y = y;
                c.z = z;
                if (alone && place >= 0) c.place = place;
                else {
                    c.place = place(x, y, z, shown);
                    if (alone) place = c.place;
                }
                calls.get(l).add(c);
                last[l] = alone ? null : c;
            }
            int start = kept.vantix$starts()[l];
            if (order != null) c.add(first, draw.indexCount(), start);
            else if (groups == null) quads(c, start, 0, draw.indexCount() / 6);
            else facing(c, start, groups[l], at, camera);
        }
    }

    private int place(int x, int y, int z, float shown) {
        if (shown == 1) for (int i = places.size() - 1; i >= 0; i--) {
            var p = places.get(i);
            if (p.x() == x && p.y() == y && p.z() == z && p.visibility() == 1) return i;
        }
        places.add(new DynamicUniforms.ChunkSectionInfo(view, x, y, z, shown, wide, high));
        return places.size() - 1;
    }

    /** What to add to. Glass and water have to stay in order, so only the last one will do for them. */
    private Call find(int l, int x, int y, int z, GpuBuffer corners, GpuBuffer order, IndexType kind) {
        Call c = last[l];
        if (c != null && c.x == x && c.y == y && c.z == z && c.corners == corners && c.order == order && c.kind == kind) return c;
        if (l == TRANSLUCENT) return null;
        List<Call> all = calls.get(l);
        for (int i = all.size() - 1; i >= 0; i--) {
            c = all.get(i);
            if (c.x == x && c.y == y && c.z == z && c.corners == corners && c.order == order && c.kind == kind && places.get(c.place).visibility() == 1) return last[l] = c;
        }
        return null;
    }

    /** The groups are what may face anywhere, then down, up, north, south, west and east. Models may stick out a block. */
    private void facing(Call c, int start, int[] ends, BlockPos at, Vec3 camera) {
        double x = camera.x - at.getX(), y = camera.y - at.getY(), z = camera.z - at.getZ();
        int seen = 1 | (y < 17 ? 2 : 0) | (y > -1 ? 4 : 0) | (z < 17 ? 8 : 0) | (z > -1 ? 16 : 0) | (x < 17 ? 32 : 0) | (x > -1 ? 64 : 0);
        int from = 0;
        for (int g = 0, begin = 0; g <= 7; begin = g < 7 ? ends[g] : 0, g++) {
            if (g < 7 && (seen >> g & 1) != 0) continue;
            if (begin > from) quads(c, start, from, begin);
            if (g < 7) from = ends[g];
        }
    }

    private void quads(Call c, int start, int from, int to) {
        most = Math.max(most, (to - from) * 6);
        c.add(0, (to - from) * 6, start + from * 4);
    }

    // drawing

    public void draw(ChunkSectionsToRender with, ChunkSectionLayerGroup group, GpuSampler sampler) {
        RenderSystem.AutoStorageIndexBuffer quads = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        GpuBuffer order = most == 0 ? null : quads.getBuffer(most);
        IndexType kind = most == 0 ? null : quads.type();
        Minecraft mc = Minecraft.getInstance();
        boolean wires = SharedConstants.DEBUG_HOTKEYS && mc.wireframe;
        RenderTarget target = group.outputTarget();
        DeviceInfo device = RenderSystem.getDevice().getDeviceInfo();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Section layers for " + group.label(),
                target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
            RenderSystem.bindDefaultUniforms(pass);
            pass.bindTexture("Sampler0", with.textureView(), sampler);
            pass.bindTexture("Sampler2", mc.gameRenderer.lightmap(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            for (ChunkSectionLayer layer : group.layers()) {
                List<Call> all = calls.get(layer.ordinal());
                if (all.isEmpty()) continue;
                pass.setPipeline(wires ? RenderPipelines.WIREFRAME : layer.pipeline());
                boolean back = layer == ChunkSectionLayer.TRANSLUCENT;
                for (int i = 0, n = all.size(); i < n; i++) {
                    Call c = all.get(back ? n - 1 - i : i);
                    if (c.count == 0) continue;
                    pass.setUniform("ChunkSection", uniforms[c.place]);
                    pass.setVertexBuffer(0, c.corners.slice());
                    IndexType k = c.order == null ? kind : c.kind;
                    pass.setIndexBuffer(c.order == null ? order : c.order, k);
                    all(pass, c, k, back, device);
                }
            }
        }
    }

    private void all(RenderPass pass, Call c, IndexType kind, boolean back, DeviceInfo device) {
        int n = c.count;
        if (n > 1 && device.features().multiDrawDirectSeparate()) {
            if (numbers.capacity() < n * 2) {
                MemoryUtil.memFree(numbers);
                numbers = MemoryUtil.memAllocInt(n * 4);
            }
            if (firsts.capacity() < n) {
                MemoryUtil.memFree(firsts);
                firsts = MemoryUtil.memAllocPointer(n * 2);
            }
            numbers.clear();
            firsts.clear();
            for (int i = 0; i < n; i++) {
                int j = back ? n - 1 - i : i;
                firsts.put(i, (long) c.first[j] * kind.bytes);
                numbers.put(i, c.many[j]);
                numbers.put(n + i, c.start[j]);
            }
            pass.multiDrawIndexed(firsts, numbers.slice(0, n), numbers.slice(n, n), n);
        } else if (n > 1 && device.features().multiDrawDirectInterleaved()) {
            int limit = Math.max(1, device.limits().maxMultiDrawDirectInterleavedDrawCount());
            if (numbers.capacity() < n * 3) {
                MemoryUtil.memFree(numbers);
                numbers = MemoryUtil.memAllocInt(n * 6);
            }
            numbers.clear();
            for (int i = 0; i < n; i++) {
                int j = back ? n - 1 - i : i;
                numbers.put(i * 3, c.first[j]).put(i * 3 + 1, c.many[j]).put(i * 3 + 2, c.start[j]);
            }
            for (int i = 0; i < n; i += limit) {
                int some = Math.min(limit, n - i);
                pass.multiDrawIndexed(numbers.slice(i * 3, some * 3), 1, 0, some);
            }
        } else for (int i = 0; i < n; i++) {
            int j = back ? n - 1 - i : i;
            pass.drawIndexed(c.many[j], 1, c.first[j], c.start[j], 0);
        }
    }
}
