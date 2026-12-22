package vantix.speed.mixin.world;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.speed.Loaded;

/** Bees look into their hive only while it's there. */
@Mixin(Bee.class)
abstract class BeeMixin {
    @Shadow private BlockPos hivePos;

    @WrapMethod(method = "getBeehiveBlockEntity")
    private BeehiveBlockEntity vantix$there(Operation<BeehiveBlockEntity> game) {
        return hivePos != null && !Loaded.at(((Bee) (Object) this).level(), hivePos) ? null : game.call();
    }
}
