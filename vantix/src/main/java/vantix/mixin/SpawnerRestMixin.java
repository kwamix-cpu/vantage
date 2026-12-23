package vantix.mixin;

import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.draw.Resting;

/** A spawner with nobody near stands still. */
@Mixin(SpawnerBlockEntity.class)
public abstract class SpawnerRestMixin implements Resting {
    @Shadow public abstract BaseSpawner getSpawner();

    @Override
    public boolean vantix$resting() {
        BlockEntity me = (BlockEntity) (Object) this;
        SpawnerSpinAccessor spawner = (SpawnerSpinAccessor) getSpawner();
        return spawner.vantix$spin() == spawner.vantix$lastSpin() && !spawner.vantix$near(me.getLevel(), me.getBlockPos());
    }
}
