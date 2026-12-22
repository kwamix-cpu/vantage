package vantix.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** What blocks look like from each side. */
public final class BlockLooks {
    private BlockLooks() {}

    /** The color a block would have there. */
    public static int color(BlockState state, BlockAndTintGetter level, BlockPos pos, int tint) {
        int color = Minecraft.getInstance().getBlockColors().getColor(state, level, pos, tint);
        return color == -1 ? -1 : 0xFF000000 | color;
    }

    /** The texture on each side, by the number of the side. */
    public static TextureAtlasSprite[] sides(BlockState state) {
        var model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
        List<BlockModelPart> parts = new ArrayList<>();
        model.collectParts(RandomSource.create(42), parts);
        TextureAtlasSprite[] out = new TextureAtlasSprite[6];
        for (Direction d : Direction.values()) out[d.ordinal()] = side(parts, d);
        for (int i = 0; i < 6; i++) if (out[i] == null) out[i] = model.particleIcon();
        return out;
    }

    private static TextureAtlasSprite side(List<BlockModelPart> parts, Direction side) {
        for (BlockModelPart p : parts) for (BakedQuad q : p.getQuads(side)) return q.sprite();
        for (BlockModelPart p : parts) for (BakedQuad q : p.getQuads(null)) if (q.direction() == side) return q.sprite();
        return null;
    }
}
