package vantix.speed.mixin.rest;

import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.speed.Rests;

@Mixin(targets = "net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity")
abstract class EntryMixin implements Rests.Entry {
    @Shadow @Final private BlockEntity blockEntity;

    @Override public Object vantix$entity() { return blockEntity; }
}
