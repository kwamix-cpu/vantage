package vantix.speed.mixin.mob;

import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.speed.GoalNotes;

@Mixin(WrappedGoal.class)
abstract class WrappedGoalMixin implements GoalNotes {
    @Shadow @Final private Goal goal;

    @Override public int vantix$controls() { return ((GoalNotes) goal).vantix$controls(); }
}
