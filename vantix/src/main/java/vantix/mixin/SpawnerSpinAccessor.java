package vantix.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(BaseSpawner.class)
public interface SpawnerSpinAccessor {
    @Accessor("spin") double vantix$spin();
    @Accessor("oSpin") double vantix$lastSpin();
    @Invoker("isNearPlayer") boolean vantix$near(Level level, BlockPos pos);
}
