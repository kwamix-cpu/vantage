package vantix.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** What blocks look like from each side. */
public final class BlockLooks {
    private BlockLooks() {}

    /** The color a block would have there. */
    public static int color(BlockState state, BlockAndTintGetter level, BlockPos pos, int tint) {
        var source = Minecraft.getInstance().getBlockColors().getTintSource(state, tint);
        return source == null ? -1 : 0xFF000000 | source.colorInWorld(state, level, pos);
    }

    /** The texture on each side, by the number of the side. */
    public static TextureAtlasSprite[] sides(BlockState state) {
        var model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(RandomSource.create(42), parts);
        TextureAtlasSprite[] out = new TextureAtlasSprite[6];
        for (Direction d : Direction.values()) out[d.ordinal()] = side(parts, d);
        for (int i = 0; i < 6; i++) if (out[i] == null) out[i] = model.particleMaterial().sprite();
        return out;
    }

    private static TextureAtlasSprite side(List<BlockStateModelPart> parts, Direction side) {
        for (BlockStateModelPart p : parts) for (BakedQuad q : p.getQuads(side)) return q.materialInfo().sprite();
        for (BlockStateModelPart p : parts) for (BakedQuad q : p.getQuads(null)) if (q.direction() == side) return q.materialInfo().sprite();
        return null;
    }
}
