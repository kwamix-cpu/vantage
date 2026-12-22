package vantix.speed.mixin.brain;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemorySlot;
import net.minecraft.world.entity.schedule.Activity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.MemoryId;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A villager has around a hundred things it could do and fifty it can remember, and the game goes through all of them in
 * maps several times a tick. Here they're arrays in the same order, with a note of which ones are running and which
 * memories will fade.
 */
@Mixin(Brain.class)
abstract class BrainMixin<E extends LivingEntity> {
    @Shadow @Final private Map<MemoryModuleType<?>, MemorySlot<?>> memories;
    @Shadow @Final private Map<Integer, Map<Activity, Set<BehaviorControl<? super E>>>> availableBehaviorsByPriority;
    @Shadow @Final private Set<Activity> activeActivities;

    @Unique private MemorySlot<?>[] vantix$slots;
    @Unique private final List<MemorySlot<?>> vantix$fading = new ArrayList<>();

    /** Groups of things to do that belong to one activity, in the game's order. Null when they have to be sorted out again. */
    @Unique private Activity[] vantix$groups;
    @Unique private int[] vantix$starts;
    @Unique private BehaviorControl<? super E>[] vantix$all;
    @Unique private long[] vantix$running;
    /** Something may have started or stopped without a note of it. */
    @Unique private boolean vantix$unsure;
    @Unique private boolean vantix$twice;

    @Inject(method = "registerMemory", at = @At("RETURN"))
    private void vantix$slot(MemoryModuleType<?> type, CallbackInfo ci) {
        int id = ((MemoryId) type).vantix$id();
        if (vantix$slots == null) vantix$slots = new MemorySlot<?>[Math.max(id + 1, 128)];
        else if (id >= vantix$slots.length) vantix$slots = Arrays.copyOf(vantix$slots, id + 32);
        vantix$slots[id] = memories.get(type);
    }

    @SuppressWarnings("unchecked")
    @WrapMethod(method = "getMemorySlotIfPresent")
    private <T> MemorySlot<T> vantix$find(MemoryModuleType<T> type, Operation<MemorySlot<T>> game) {
        MemorySlot<?>[] s = vantix$slots;
        int id = ((MemoryId) type).vantix$id();
        return s == null || id >= s.length ? null : (MemorySlot<T>) s[id];
    }

    @Inject(method = "setMemoryInternal(Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;Ljava/lang/Object;J)V", at = @At("RETURN"))
    private <U> void vantix$fades(MemoryModuleType<U> type, U value, long time, CallbackInfo ci) {
        int id = ((MemoryId) type).vantix$id();
        MemorySlot<?> s = vantix$slots == null || id >= vantix$slots.length ? null : vantix$slots[id];
        if (s != null && s.canExpire() && !vantix$fading.contains(s)) vantix$fading.add(s);
    }

    @WrapMethod(method = "forgetOutdatedMemories")
    private void vantix$forget(Operation<Void> game) {
        List<MemorySlot<?>> f = vantix$fading;
        for (int i = f.size() - 1; i >= 0; i--) {
            MemorySlot<?> s = f.get(i);
            s.tick();
            if (!s.canExpire()) {
                MemorySlot<?> last = f.removeLast();
                if (last != s) f.set(i, last);
            }
        }
    }

    @Inject(method = {"addActivity", "removeAllBehaviors"}, at = @At("RETURN"))
    private void vantix$changed(CallbackInfo ci) { vantix$groups = null; }

    @Inject(method = "stopAll", at = @At("RETURN"))
    private void vantix$stopped(CallbackInfo ci) { vantix$unsure = true; }

    @SuppressWarnings("unchecked")
    @Unique
    private void vantix$sort() {
        List<Activity> groups = new ArrayList<>();
        List<BehaviorControl<? super E>> all = new ArrayList<>();
        int[] starts = new int[8];
        for (Map<Activity, Set<BehaviorControl<? super E>>> byActivity : availableBehaviorsByPriority.values()) {
            for (Map.Entry<Activity, Set<BehaviorControl<? super E>>> e : byActivity.entrySet()) {
                groups.add(e.getKey());
                if (starts.length <= groups.size()) starts = Arrays.copyOf(starts, starts.length * 2);
                all.addAll(e.getValue());
                starts[groups.size()] = all.size();
            }
        }
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        seen.addAll(all);
        vantix$twice = seen.size() != all.size();
        vantix$groups = groups.toArray(new Activity[0]);
        vantix$starts = starts;
        vantix$all = all.toArray(new BehaviorControl[0]);
        vantix$running = new long[all.size() + 63 >> 6];
        vantix$unsure = true;
    }

    @Unique
    private void vantix$look() {
        vantix$unsure = false;
        for (int i = 0; i < vantix$all.length; i++) vantix$note(i);
    }

    @Unique
    private void vantix$note(int i) {
        if (vantix$all[i].getStatus() == Behavior.Status.RUNNING) vantix$running[i >> 6] |= 1L << i;
        else vantix$running[i >> 6] &= ~(1L << i);
    }

    @WrapMethod(method = "startEachNonRunningBehavior")
    private void vantix$start(ServerLevel level, E body, Operation<Void> game) {
        if (vantix$groups == null) vantix$sort();
        if (vantix$twice) {
            game.call(level, body);
            return;
        }
        if (vantix$unsure) vantix$look();
        long time = level.getGameTime();
        Activity[] groups = vantix$groups;
        BehaviorControl<? super E>[] all = vantix$all;
        int[] starts = vantix$starts;
        long[] running = vantix$running;
        for (int g = 0; g < groups.length; g++) {
            if (!activeActivities.contains(groups[g])) continue;
            for (int i = starts[g], end = starts[g + 1]; i < end; i++) {
                if (vantix$unsure ? all[i].getStatus() != Behavior.Status.STOPPED : (running[i >> 6] & 1L << i) != 0) continue;
                all[i].tryStart(level, body, time);
                if (all[i].getStatus() == Behavior.Status.RUNNING) running[i >> 6] |= 1L << i;
            }
        }
    }

    @WrapMethod(method = "tickEachRunningBehavior")
    private void vantix$run(ServerLevel level, E body, Operation<Void> game) {
        if (vantix$groups == null) vantix$sort();
        if (vantix$twice) {
            game.call(level, body);
            return;
        }
        if (vantix$unsure) vantix$look();
        long time = level.getGameTime();
        BehaviorControl<? super E>[] all = vantix$all;
        long[] now = vantix$running;
        for (int w = 0; w < now.length; w++) {
            for (long left = now[w]; left != 0; left &= left - 1) {
                int i = (w << 6) + Long.numberOfTrailingZeros(left);
                all[i].tickOrStop(level, body, time);
                if (all[i].getStatus() != Behavior.Status.RUNNING) now[w] &= ~(1L << i);
            }
        }
    }
}
