package vantix.compat;

import com.mojang.blaze3d.vertex.QuadInstance;
import net.caffeinemc.mods.sodium.client.render.model.QuadViewImpl;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/** Lights a face with the game's own smooth light. */
public final class PathLight {
    private PathLight() {}

    private static final ThreadLocal<BlockModelLighter> LIGHTER = ThreadLocal.withInitial(BlockModelLighter::new);

    public static void light(QuadViewImpl quad, BlockAndTintGetter level, BlockState state, BlockPos pos, float[] shade, int[] light) {
        var face = new BakedQuad(at(quad, 0), at(quad, 1), at(quad, 2), at(quad, 3), 0, 0, 0, 0, quad.sodium$getLightFace(),
                new BakedQuad.MaterialInfo(null, null, null, null, null, -1, quad.shadeDirectionOverride(), 0));
        var out = new QuadInstance();
        LIGHTER.get().prepareQuadAmbientOcclusion(level, state, pos, face, out);
        for (int i = 0; i < 4; i++) {
            shade[i] = (out.getColor(i) & 0xFF) / 255f;
            light[i] = out.getLightCoords(i);
        }
    }

    private static Vector3f at(QuadViewImpl quad, int i) { return new Vector3f(quad.sodium$getX(i), quad.sodium$getY(i), quad.sodium$getZ(i)); }
}
