package vantix.speed.mixin.brain;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.schedule.Activity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A villager has around a hundred things it could do, and the game goes through all of them in maps several times a tick.
 * Here they're in an array in the same order, with a note of which ones are running.
 */
@Mixin(Brain.class)
abstract class BrainMixin<E extends LivingEntity> {
    @Shadow @Final private Map<Integer, Map<Activity, Set<BehaviorControl<? super E>>>> availableBehaviorsByPriority;
    @Shadow @Final private Set<Activity> activeActivities;

    /** Groups of things to do that belong to one activity, in the game's order. Null when they have to be sorted out again. */
    @Unique private Activity[] vantix$groups;
    @Unique private int[] vantix$starts;
    @Unique private BehaviorControl<? super E>[] vantix$all;
    @Unique private long[] vantix$running;
    /** Something may have started or stopped without a note of it. */
    @Unique private boolean vantix$unsure;
    @Unique private boolean vantix$twice;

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
