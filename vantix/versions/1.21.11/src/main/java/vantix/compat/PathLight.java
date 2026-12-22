package vantix.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.caffeinemc.mods.sodium.client.render.model.QuadViewImpl;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

import java.util.List;

/** Lights a face with the game's own smooth light. */
public final class PathLight {
    private PathLight() {}

    public static void light(QuadViewImpl quad, BlockAndTintGetter level, BlockState state, BlockPos pos, float[] shade, int[] light) {
        var face = new BakedQuad(at(quad, 0), at(quad, 1), at(quad, 2), at(quad, 3), 0, 0, 0, 0, -1, quad.getLightFace(),
                null, quad.hasShade(), 0);
        Minecraft.getInstance().getBlockRenderer().getModelRenderer()
                .tesselateWithAO(level, List.of(new One(List.of(face))), state, pos, new PoseStack(), new Catch(shade, light), false, 0);
    }

    private static Vector3f at(QuadViewImpl quad, int i) { return new Vector3f(quad.getX(i), quad.getY(i), quad.getZ(i)); }

    /** A model of only this face. */
    private record One(List<BakedQuad> faces) implements BlockModelPart {
        @Override public List<BakedQuad> getQuads(Direction side) { return side == null ? faces : List.of(); }

        @Override public boolean useAmbientOcclusion() { return true; }

        @Override public TextureAtlasSprite particleIcon() { return faces.getFirst().sprite(); }
    }

    /** Keeps the light the game worked out and draws nothing. */
    private record Catch(float[] shade, int[] light) implements VertexConsumer {
        @Override public void putBulkData(PoseStack.Pose pose, BakedQuad quad, float[] brightness, float r, float g, float b, float a, int[] lights, int overlay) {
            System.arraycopy(brightness, 0, shade, 0, 4);
            System.arraycopy(lights, 0, light, 0, 4);
        }

        @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }

        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }

        @Override public VertexConsumer setColor(int color) { return this; }

        @Override public VertexConsumer setUv(float u, float v) { return this; }

        @Override public VertexConsumer setUv1(int u, int v) { return this; }

        @Override public VertexConsumer setUv2(int u, int v) { return this; }

        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }

        @Override public VertexConsumer setLineWidth(float width) { return this; }
    }
}
