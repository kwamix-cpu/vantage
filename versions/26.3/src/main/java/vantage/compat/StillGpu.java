package vantage.compat;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;
import vantage.mixin.RenderPipelineInvoker;
import vantage.mixin.RenderSetupAccessor;
import vantage.mixin.RenderTypeAccessor;
import vantage.vantix.Shaders;
import vantage.vantix.Still;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The part of {@link Still} that talks to this version's renderer. */
public final class StillGpu {
    private StillGpu() {}

    /** The vertices of one render type in one section. */
    public record Part(RenderType type, GpuBuffer buffer, int indices) {
        public void close() { buffer.close(); }
    }

    // ------------------------------------------------------------------ what the game's renderers draw, kept

    /** Takes what a block entity's renderer submits and writes it down right away. */
    public static final class Capture implements SubmitNodeCollector, Font.GlyphVisitor, AutoCloseable {
        private final Map<RenderType, ByteBufferBuilder> memory = new LinkedHashMap<>();
        private final Map<RenderType, BufferBuilder> builders = new LinkedHashMap<>();
        private final CameraRenderState camera = new CameraRenderState();
        private boolean failed;
        private Matrix4f textPose;
        private int textLight;
        private Font.DisplayMode textMode;

        public boolean failed() { return failed; }

        public void submit(BlockEntityRenderer<?, BlockEntityRenderState> renderer, BlockEntityRenderState state, int x, int y, int z) {
            PoseStack pose = new PoseStack();
            pose.translate(x, y, z);
            renderer.submit(state, pose, this, camera);
        }

        private VertexConsumer buffer(RenderType type) {
            if (type.primitiveTopology() != PrimitiveTopology.QUADS || type.isOutline()) failed = true;
            return builders.computeIfAbsent(type, t -> new BufferBuilder(memory.computeIfAbsent(t, u -> new ByteBufferBuilder(16384)), t.primitiveTopology(), t.format()));
        }

        /** Everything written so far, on the graphics card. */
        public List<Part> upload() {
            List<Part> parts = new ArrayList<>();
            builders.forEach((type, builder) -> {
                try (MeshData mesh = builder.build()) {
                if (mesh != null) parts.add(new Part(type, RenderSystem.getDevice().createBuffer(() -> "Vantix still blocks", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer()), mesh.drawState().indexCount()));
                }
            });
            return parts;
        }

        @Override public void close() { memory.values().forEach(ByteBufferBuilder::close); }

        @Override public OrderedSubmitNodeCollector order(int order) { return this; }

        @Override
        public <S> void submitModel(Model<? super S> model, S state, PoseStack pose, RenderType type, int light, int overlay, int tint,
                                    @Nullable UvMapping sprite, int outline) {
            VertexConsumer to = buffer(type);
            model.setupAnim(state);
            model.renderToBuffer(pose, sprite == null ? to : sprite.wrap(to), light, overlay, tint);
        }

        @Override
        public void submitText(PoseStack pose, float x, float y, FormattedCharSequence text, boolean shadow, Font.DisplayMode mode, int light, int color, int background, int outline) {
            if (outline != 0 || moves(text)) {
                failed = true;
                return;
            }
            textPose = pose.last().pose();
            textLight = light;
            textMode = mode;
            Minecraft.getInstance().font.prepareText(text, x, y, color, shadow, false, background).visit(this);
        }

        /** Obfuscated text is different every frame. */
        private static boolean moves(FormattedCharSequence text) { return !text.accept((i, style, c) -> !style.isObfuscated()); }

        @Override public void acceptRenderable(TextRenderable r) { r.render(textPose, buffer(r.renderType(textMode)), textLight, false); }

        // nothing that stands still draws with these, so the block entity is left to the game
        @Override public void submitTextBackground(PoseStack p, float a, float b, float c, float d, int e, Font.DisplayMode m, int l) { failed = true; }
        @Override public <S> void submitCrumblingOverlay(Model<? super S> m, S s, PoseStack p, RenderType t, int a, int b, int c, ModelFeatureRenderer.CrumblingOverlay o) { failed = true; }
        @Override public void submitShadow(PoseStack p, float r, List<EntityRenderState.ShadowPiece> l) { failed = true; }
        @Override public void submitNameTag(PoseStack p, @Nullable Vec3 at, int y, Component c, boolean s, int l, CameraRenderState cam) { failed = true; }
        @Override public void submitFlame(PoseStack p, EntityRenderState s, Quaternionf q) { failed = true; }
        @Override public void submitLeash(PoseStack p, EntityRenderState.LeashState s) { failed = true; }
        @Override public void submitMovingBlock(PoseStack p, MovingBlockRenderState s, int o) { failed = true; }
        @Override public void submitBlockModel(PoseStack p, RenderType t, List<BlockStateModelPart> l, int[] c, int a, int b, int d) { failed = true; }
        @Override public void submitBreakingBlockModel(PoseStack p, List<BlockStateModelPart> l, int s, boolean b) { failed = true; }
        @Override public void submitShapeOutline(PoseStack p, VoxelShape s, RenderType t, int c, float w, boolean b) { failed = true; }
        @Override public void submitItem(PoseStack p, ItemDisplayContext c, int a, int b, int d, int[] t, ItemQuads q, ItemStackRenderState.FoilType f) { failed = true; }
        @Override public void submitCustomGeometry(PoseStack p, RenderType t, SubmitNodeCollector.CustomGeometryRenderer r) { failed = true; }
        @Override public void submitQuadParticleGroup(QuadParticleRenderState s) { failed = true; }
        @Override public void submitGizmoPrimitives(DrawableGizmoPrimitives.Group g, CameraRenderState c, boolean b) { failed = true; }
    }

    // ------------------------------------------------------------------ drawing

    private record Draw(PreparedRenderType type, CompiledRenderPipeline pipeline, List<Part> parts, List<GpuBufferSlice> places, GpuBuffer index) {}

    private static final Map<RenderPipeline, RenderPipeline> PIPELINES = new HashMap<>();
    private static final List<Draw> DRAWS = new ArrayList<>();
    private static final Vector4f WHITE = new Vector4f(1, 1, 1, 1);
    private static final Matrix4f SAME = new Matrix4f();

    public static Vec3 camera() { return Minecraft.getInstance().gameRenderer.mainCamera().position(); }

    /** Sorts the sections' parts by render type, so each type is set up once, and see-through text comes last. */
    public static void prepare(List<Still.Mesh> meshes, Vec3 camera) {
        Map<RenderType, Draw> byType = new LinkedHashMap<>();
        // a pass can't make or fill buffers, so what it needs is ready before it opens
        int most = 0;
        for (Still.Mesh mesh : meshes) for (Part part : mesh.parts) most = Math.max(most, part.indices);
        GpuBuffer index = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).getBuffer(most);
        DRAWS.clear();
        for (Still.Mesh mesh : meshes) {
            Vector3f at = new Vector3f((float) (mesh.x - camera.x), (float) (mesh.y - camera.y), (float) (mesh.z - camera.z));
            for (Part part : mesh.parts) {
                Draw d = byType.computeIfAbsent(part.type, t -> new Draw(t.prepare(), RenderSystem.getCompiledPipeline(PIPELINES.computeIfAbsent(t.pipeline(), StillGpu::moved)), new ArrayList<>(), new ArrayList<>(), index));
                Matrix4f view = RenderSystem.getModelViewMatrixCopy();
                var layer = ((RenderSetupAccessor) (Object) ((RenderTypeAccessor) part.type).vantage$state()).vantage$layer().getModifier();
                if (layer != null) layer.accept(view);
                d.parts.add(part);
                d.places.add(RenderSystem.getDynamicUniforms().writeTransform(view, WHITE, at, SAME));
            }
        }
        for (int blended = 0; blended < 2; blended++)
            for (var e : byType.entrySet()) if (e.getKey().hasBlending() == (blended == 1)) DRAWS.add(e.getValue());
    }

    private static RenderPipeline moved(RenderPipeline p) {
        var shaders = new java.util.EnumMap<>(p.getShaders());
        shaders.computeIfPresent(ShaderType.VERTEX, (type, id) -> Identifier.fromNamespaceAndPath("vantage", Shaders.MOVED + id.getNamespace() + "/" + id.getPath()));
        return RenderPipelineInvoker.vantage$create(p.getLocation().withPrefix("vantix/"), shaders, p.getShaderDefines(), p.getBindGroupLayouts(),
                p.getColorTargetStates().toArray(ColorTargetState[]::new), p.getDepthStencilState(), p.getPolygonMode(), p.isCull(),
                p.getVertexFormatBindings().toArray(VertexFormat[]::new), p.getPrimitiveTopology(), 0, 0);
    }

    /** In the pass the game has open for its solid entities. */
    public static void draw(@Nullable Object open) {
        RenderPass pass = (RenderPass) open;
        for (Draw d : DRAWS) {
            pass.setPipeline(d.pipeline);
            RenderSystem.bindDefaultUniforms(pass);
            for (var t : d.type.textures()) pass.setUniform(t.name(), t.textureView(), t.sampler());
            pass.setIndexBuffer(d.index, RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).type());
            for (int i = 0; i < d.parts.size(); i++) {
                pass.setUniform("DynamicTransforms", d.places.get(i));
                pass.setVertexBuffer(0, d.parts.get(i).buffer.slice());
                pass.drawIndexed(d.parts.get(i).indices, 1, 0, 0, 0);
            }
        }
        DRAWS.clear();
    }
}
