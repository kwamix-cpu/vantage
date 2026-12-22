package vantix.speed.mixin.blocks;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.redstone.RedstoneWireEvaluator;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.speed.Wire;

@Mixin(RedstoneWireEvaluator.class)
abstract class WireKindMixin implements Wire {
    @Shadow @Final protected RedstoneWireBlock wireBlock;

    @Override public Block vantix$wire() { return wireBlock; }
}
