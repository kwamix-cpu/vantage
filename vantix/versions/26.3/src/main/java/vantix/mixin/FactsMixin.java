package vantix.mixin;

import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantix.terrain.Facts;

@Mixin(BlockState.class)
public abstract class FactsMixin implements Facts {
    @Unique private int vantix$facts;

    @Override public int vantix$facts() { return vantix$facts; }

    @Override public void vantix$facts(int facts) { vantix$facts = facts; }
}
