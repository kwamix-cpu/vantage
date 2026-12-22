package vantix.ctm;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** One side of a block while its chunk is built, whichever way this version of the game hands it over. */
public interface Face {
    float x(int i);

    float y(int i);

    float z(int i);

    float u(int i);

    float v(int i);

    void pos(int i, float x, float y, float z);

    void uv(int i, float u, float v);

    /** The side of the block it's on. */
    Direction side();

    TextureAtlasSprite sprite();

    /** Tells the one that draws it that the texture is another now. */
    void changed(TextureAtlasSprite to);

    /** For a texture laid over the block's own: how see-through it is, and the color it gets from a block, or none. */
    void over(Rule rule, TextureAtlasSprite sprite, BlockPos pos);

    void glow();

    /** Starts another face like this one, added to the block with {@link #done}. */
    Face copy();

    void done();

    /** What another block looks like from a side, for blocks that hide as another. */
    BlockState seen(BlockState state, BlockPos pos, Direction side, BlockState from, BlockPos fromPos);
}
