package vantix.compat;

import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableMesh;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadTransform;
import net.fabricmc.fabric.api.client.renderer.v1.sprite.FabricTextureAtlas;
import net.fabricmc.fabric.api.client.renderer.v1.sprite.SpriteFinder;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import vantix.config.Prefs;
import vantix.ctm.Face;
import vantix.ctm.Joiner;
import vantix.ctm.Look;
import vantix.ctm.Rule;

import java.util.List;
import java.util.function.Predicate;

/** A block that changes with what's next to it. */
public final class JoinedModel implements BlockStateModel {
    private static final ThreadLocal<Quads> QUADS = ThreadLocal.withInitial(Quads::new);

    private final BlockStateModel model;
    private final Look look;

    public JoinedModel(BlockStateModel model, Look look) {
        this.model = model;
        this.look = look;
    }

    @Override public void emitQuads(QuadEmitter out, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<@Nullable Direction> hidden) {
        boolean connect = Prefs.World.CONNECTED.on(), glow = Prefs.World.GLOWING.on();
        if (!connect && !glow && !Prefs.World.PANES.on()) {
            model.emitQuads(out, level, pos, state, random, hidden);
            return;
        }
        Quads quads = QUADS.get();
        quads.connect = connect;
        quads.glow = glow;
        quads.level = level;
        quads.joiner.start(look, level, pos, state);
        out.pushTransform(quads);
        try {
            model.emitQuads(out, level, pos, state, random, hidden);
        } finally {
            out.popTransform();
            quads.level = null;
        }
        quads.addMore(out);
    }

    /** It's different in each place. */
    @Override public @Nullable Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) { return null; }

    @Override public void collectParts(RandomSource random, List<BlockStateModelPart> parts) { model.collectParts(random, parts); }

    @Override public Material.Baked particleMaterial() { return model.particleMaterial(); }

    @Override public int materialFlags() { return model.materialFlags(); }

    @Override public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) { return model.particleMaterial(level, pos, state); }

    @Override public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) { return model.materialFlags(level, pos, state, random); }

    private static final class Quads implements QuadTransform {
        final Joiner joiner = new Joiner();
        final MutableMesh more = Renderer.get().mutableMesh();
        final Quad quad = new Quad(), copy = new Quad();
        boolean connect, glow, any;
        BlockAndTintGetter level;

        @Override public boolean transform(MutableQuadView q) {
            quad.q = q;
            quad.sprite = null;
            return joiner.join(quad, connect, glow);
        }

        void addMore(QuadEmitter out) {
            if (!any) return;
            any = false;
            more.outputTo(out);
            more.clear();
        }

        final class Quad implements Face {
            MutableQuadView q;
            TextureAtlasSprite sprite;

            @Override public float x(int i) { return q.x(i); }

            @Override public float y(int i) { return q.y(i); }

            @Override public float z(int i) { return q.z(i); }

            @Override public float u(int i) { return q.u(i); }

            @Override public float v(int i) { return q.v(i); }

            @Override public void pos(int i, float x, float y, float z) { q.pos(i, x, y, z); }

            @Override public void uv(int i, float u, float v) { q.uv(i, u, v); }

            @Override public Direction side() { return q.lightFace(); }

            @Override public TextureAtlasSprite sprite() {
                if (sprite == null) sprite = finder().find(q);
                return sprite;
            }

            @Override public void changed(TextureAtlasSprite to) {
                sprite = to;
                var see = to.contents().transparency();
                if (see.hasTranslucent()) q.chunkLayer(ChunkSectionLayer.TRANSLUCENT);
                else if (see.hasTransparent() && q.chunkLayer() == ChunkSectionLayer.SOLID) q.chunkLayer(ChunkSectionLayer.CUTOUT);
                if (to.contents().isAnimated()) q.animated(true);
            }

            @Override public void over(Rule rule, TextureAtlasSprite to, BlockPos pos) {
                sprite = to;
                q.chunkLayer(rule.seeThrough ? ChunkSectionLayer.TRANSLUCENT : ChunkSectionLayer.CUTOUT);
                q.animated(to.contents().isAnimated()).emissive(false).ambientOcclusion(TriState.TRUE).shadeDirectionOverride(null).tintIndex(-1);
                int color = rule.tintBlock == null || rule.tint < 0 ? -1 : BlockLooks.color(rule.tintBlock, level, pos, rule.tint);
                for (int i = 0; i < 4; i++) q.color(i, color);
            }

            @Override public void glow() {
                q.emissive(true).ambientOcclusion(TriState.FALSE).shadeDirectionOverride(Direction.UP);
                // it lies on the texture, and has holes where that shows
                if (q.chunkLayer() == ChunkSectionLayer.SOLID) q.chunkLayer(ChunkSectionLayer.CUTOUT);
            }

            @Override public Face copy() {
                copy.q = more.emitter().copyFrom(q);
                copy.sprite = sprite;
                return copy;
            }

            @Override public void done() {
                ((QuadEmitter) q).emit();
                any = true;
            }

            @Override public BlockState seen(BlockState state, BlockPos pos, Direction side, BlockState from, BlockPos fromPos) {
                return state.getAppearance(level, pos, side, from, fromPos);
            }
        }
    }

    private static SpriteFinder finder() { return ((FabricTextureAtlas) Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS)).spriteFinder(); }
}
