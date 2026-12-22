package vantix.speed.mixin.brain;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.GateBehavior;
import net.minecraft.world.entity.ai.behavior.ShufflingList;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.speed.Shuffled;

import java.util.Set;

/** One of several things to do, picked with plain loops. */
@Mixin(GateBehavior.class)
abstract class GateBehaviorMixin<E extends LivingEntity> {
    @Shadow @Final private Set<MemoryModuleType<?>> exitErasedMemories;
    @Shadow @Final private GateBehavior.OrderPolicy orderPolicy;
    @Shadow @Final private GateBehavior.RunningPolicy runningPolicy;
    @Shadow @Final private ShufflingList<BehaviorControl<? super E>> behaviors;
    @Shadow private Behavior.Status status;

    @Shadow protected abstract boolean hasRequiredMemories(E body);

    @SuppressWarnings("unchecked")
    @WrapMethod(method = "tryStart")
    private boolean vantix$start(ServerLevel level, E body, long time, Operation<Boolean> game) {
        boolean one = runningPolicy == GateBehavior.RunningPolicy.RUN_ONE;
        if (!one && runningPolicy != GateBehavior.RunningPolicy.TRY_ALL) return game.call(level, body, time);
        if (!hasRequiredMemories(body)) return false;
        status = Behavior.Status.RUNNING;
        orderPolicy.apply(behaviors);
        Shuffled<BehaviorControl<? super E>> all = (Shuffled<BehaviorControl<? super E>>) behaviors;
        for (int i = 0, n = all.vantix$size(); i < n; i++) {
            BehaviorControl<? super E> b = all.vantix$at(i);
            if (b.getStatus() == Behavior.Status.STOPPED && b.tryStart(level, body, time) && one) break;
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    @WrapMethod(method = "tickOrStop")
    private void vantix$tick(ServerLevel level, E body, long time, Operation<Void> game) {
        Shuffled<BehaviorControl<? super E>> all = (Shuffled<BehaviorControl<? super E>>) behaviors;
        int n = all.vantix$size();
        boolean any = false;
        for (int i = 0; i < n; i++) {
            BehaviorControl<? super E> b = all.vantix$at(i);
            if (b.getStatus() != Behavior.Status.RUNNING) continue;
            b.tickOrStop(level, body, time);
        }
        for (int i = 0; i < n && !any; i++) any = all.vantix$at(i).getStatus() == Behavior.Status.RUNNING;
        if (!any) ((GateBehavior<E>) (Object) this).doStop(level, body, time);
    }

    @SuppressWarnings("unchecked")
    @WrapMethod(method = "doStop")
    private void vantix$stop(ServerLevel level, E body, long time, Operation<Void> game) {
        status = Behavior.Status.STOPPED;
        Shuffled<BehaviorControl<? super E>> all = (Shuffled<BehaviorControl<? super E>>) behaviors;
        for (int i = 0, n = all.vantix$size(); i < n; i++) {
            BehaviorControl<? super E> b = all.vantix$at(i);
            if (b.getStatus() == Behavior.Status.RUNNING) b.doStop(level, body, time);
        }
        if (exitErasedMemories.isEmpty()) return;
        Brain<?> brain = body.getBrain();
        for (MemoryModuleType<?> m : exitErasedMemories) brain.eraseMemory(m);
    }
}
