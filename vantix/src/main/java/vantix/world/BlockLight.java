package vantix.world;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import vantix.config.Prefs;

/**
 * Smooth light on blocks that don't fill their space, such as path, farmland and slabs. The game lights a face inside a
 * block by what's beside the block itself, so path next to a wall gets a shadow. Sodium lights it by what's in front of
 * the block instead; this puts back as much of the game's shadow as you pick.
 */
public final class BlockLight {
    private BlockLight() {}

    // read on the threads that build chunks
    private static volatile float share = 0.85f;
    private static volatile boolean pathsOnly, exactPaths;

    /** Changes when the world has to be built again for these settings. */
    public static int settings() {
        share = Prefs.World.BLOCK_SHADOWS.i() / 100f;
        pathsOnly = Prefs.World.PATHS_ONLY.on();
        exactPaths = Prefs.World.EXACT_PATHS.on();
        return Prefs.World.BLOCK_SHADOWS.i() * 4 + (pathsOnly ? 2 : 0) + (exactPaths ? 1 : 0);
    }

    /** Whether path is lit just as the game does it. */
    public static boolean exactPaths() { return exactPaths && Minecraft.getInstance().options.ambientOcclusion().get(); }

    public static boolean needsState() { return pathsOnly || exactPaths; }

    public static boolean path(BlockState state) { return state.is(Blocks.DIRT_PATH); }

    /** How much of the light beside the block itself is used in place of what's in front of it, for a face this deep in. */
    public static float beside(float depth, boolean path) {
        return pathsOnly && !path ? depth : depth + (1 - depth) * share;
    }
}
