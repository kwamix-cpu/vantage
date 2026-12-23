package vantix.draw;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockModelRenderState;

/**
 * Block displays and item frames that show the same block draw the same model. The game puts it together again for each of them in every frame;
 * here it's put together once, until the resource packs change.
 */
public final class SharedModels {
    private static final Map<Object, BlockModelRenderState> MODELS = new IdentityHashMap<>();
    private static final BlockModelRenderState[] FRAMES = new BlockModelRenderState[4];
    /** The game's models these were made from. */
    private static Object from;

    private SharedModels() {}

    private static void look() {
        Object now = Minecraft.getInstance().getModelManager().getBlockModelSet();
        if (now == from) return;
        from = now;
        MODELS.clear();
        java.util.Arrays.fill(FRAMES, null);
    }

    public static BlockModelRenderState block(Object state, Consumer<BlockModelRenderState> make) {
        look();
        BlockModelRenderState model = MODELS.get(state);
        if (model == null) {
            make.accept(model = new BlockModelRenderState());
            MODELS.put(state, model);
        }
        return model;
    }

    public static BlockModelRenderState frame(boolean glowing, boolean map, Consumer<BlockModelRenderState> make) {
        look();
        int i = (glowing ? 2 : 0) + (map ? 1 : 0);
        BlockModelRenderState model = FRAMES[i];
        if (model == null) make.accept(model = FRAMES[i] = new BlockModelRenderState());
        return model;
    }
}
