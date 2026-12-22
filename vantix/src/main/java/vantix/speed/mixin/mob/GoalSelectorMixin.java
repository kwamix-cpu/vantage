package vantix.speed.mixin.mob;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.GoalList;
import vantix.speed.GoalNotes;

import java.util.Set;

/** The same choosing between goals, with bits for the controls they need and a plain list to walk through. */
@Mixin(GoalSelector.class)
abstract class GoalSelectorMixin {
    @Shadow @Final @Mutable private Set<WrappedGoal> availableGoals;
    @Unique private static final int vantix$KINDS = Goal.Flag.values().length;
    /** The goal that has each control now. */
    @Unique private final WrappedGoal[] vantix$holders = new WrappedGoal[vantix$KINDS];
    @Unique private int vantix$off;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void vantix$list(CallbackInfo ci) { availableGoals = new GoalList(); }

    @Inject(method = "disableControlFlag", at = @At("HEAD"))
    private void vantix$disabled(Goal.Flag flag, CallbackInfo ci) { vantix$off |= 1 << flag.ordinal(); }

    @Inject(method = "enableControlFlag", at = @At("HEAD"))
    private void vantix$enabled(Goal.Flag flag, CallbackInfo ci) { vantix$off &= ~(1 << flag.ordinal()); }

    @Unique
    private boolean vantix$free(WrappedGoal goal, int needs) {
        for (int f = 0; needs != 0; f++, needs >>= 1) {
            if ((needs & 1) != 0 && vantix$holders[f] != null && !vantix$holders[f].canBeReplacedBy(goal)) return false;
        }
        return true;
    }

    @WrapMethod(method = "tick")
    private void vantix$tick(Operation<Void> game) {
        if (!(availableGoals instanceof GoalList goals)) {
            game.call();
            return;
        }
        ProfilerFiller profiler = Profiler.get();
        profiler.push("goalCleanup");
        WrappedGoal[] all = goals.list();
        for (int i = 0; i < all.length; ) {
            WrappedGoal g = all[i++];
            if (!g.isRunning() || (((GoalNotes) g).vantix$controls() & vantix$off) == 0 && g.canContinueToUse()) continue;
            g.stop();
            if (goals.list() != all) i = GoalList.after(all = goals.list(), g, i);
        }
        for (int f = 0; f < vantix$KINDS; f++) {
            if (vantix$holders[f] != null && !vantix$holders[f].isRunning()) vantix$holders[f] = null;
        }
        profiler.pop();
        profiler.push("goalUpdate");
        all = goals.list();
        for (int i = 0; i < all.length; ) {
            WrappedGoal g = all[i++];
            if (g.isRunning()) continue;
            int needs = ((GoalNotes) g).vantix$controls();
            if ((needs & vantix$off) != 0 || !vantix$free(g, needs) || !g.canUse()) continue;
            for (int f = 0; f < vantix$KINDS; f++) {
                if ((needs & 1 << f) == 0) continue;
                if (vantix$holders[f] != null) vantix$holders[f].stop();
                vantix$holders[f] = g;
            }
            g.start();
            if (goals.list() != all) i = GoalList.after(all = goals.list(), g, i);
        }
        profiler.pop();
        ((GoalSelector) (Object) this).tickRunningGoals(true);
    }

    @WrapMethod(method = "tickRunningGoals")
    private void vantix$run(boolean all, Operation<Void> game) {
        if (!(availableGoals instanceof GoalList goals)) {
            game.call(all);
            return;
        }
        ProfilerFiller profiler = Profiler.get();
        profiler.push("goalTick");
        WrappedGoal[] list = goals.list();
        for (int i = 0; i < list.length; ) {
            WrappedGoal g = list[i++];
            if (!g.isRunning() || !all && !g.requiresUpdateEveryTick()) continue;
            g.tick();
            if (goals.list() != list) i = GoalList.after(list = goals.list(), g, i);
        }
        profiler.pop();
    }
}
