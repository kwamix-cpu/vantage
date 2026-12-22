package vantix.mixin;

import net.minecraft.util.BitStorage;
import net.minecraft.world.level.chunk.Palette;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.terrain.Packed;

@Mixin(targets = "net.minecraft.world.level.chunk.PalettedContainer$Data")
public abstract class PackedMixin<T> implements Packed<T> {
    @Shadow @Final private BitStorage storage;
    @Shadow @Final private Palette<T> palette;

    @Override public BitStorage vantix$storage() { return storage; }

    @Override public Palette<T> vantix$palette() { return palette; }
}
