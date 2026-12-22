package vantix.speed.mixin.world;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.SleepInBed;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import org.spongepowered.asm.mixin.Mixin;
import vantix.speed.Loaded;

/** A villager whose bed is far away can't lie in it, so it needn't be loaded to see whether it's free. */
@Mixin(SleepInBed.class)
abstract class BedMixin {
    @WrapMethod(method = "checkExtraStartConditions(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;)Z")
    private boolean vantix$there(ServerLevel level, LivingEntity who, Operation<Boolean> game) {
        GlobalPos home = who.getBrain().getMemory(MemoryModuleType.HOME).orElse(null);
        return (home == null || home.dimension() != level.dimension() || Loaded.at(level, home.pos())) && game.call(level, who);
    }
}
