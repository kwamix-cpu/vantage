package vantix.speed.mixin.brain;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.Map;

/** The memories a mob needs before it can start something, as arrays. */
@Mixin(Behavior.class)
abstract class BehaviorMixin<E extends LivingEntity> {
    @Shadow @Final protected Map<MemoryModuleType<?>, MemoryStatus> entryCondition;
    @Unique private MemoryModuleType<?>[] vantix$needs;
    @Unique private MemoryStatus[] vantix$how;

    @WrapMethod(method = "hasRequiredMemories")
    private boolean vantix$ready(E body, Operation<Boolean> game) {
        MemoryModuleType<?>[] needs = vantix$needs;
        if (needs == null) {
            vantix$how = entryCondition.values().toArray(new MemoryStatus[0]);
            vantix$needs = needs = entryCondition.keySet().toArray(new MemoryModuleType<?>[0]);
        }
        Brain<?> brain = body.getBrain();
        for (int i = 0; i < needs.length; i++) {
            if (!brain.checkMemory(needs[i], vantix$how[i])) return false;
        }
        return true;
    }
}
