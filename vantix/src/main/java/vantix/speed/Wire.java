package vantix.speed;

import net.minecraft.world.level.block.Block;

/** Which block a redstone wire's power is worked out for: the game's, or one of another mod. */
public interface Wire {
    Block vantix$wire();
}
