package vantix.speed.mixin.mob;

import net.minecraft.world.entity.ai.goal.Goal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.GoalNotes;

import java.util.EnumSet;

@Mixin(Goal.class)
abstract class GoalMixin implements GoalNotes {
    @Unique private byte vantix$controls;

    @Override public int vantix$controls() { return vantix$controls; }

    @Inject(method = "setFlags", at = @At("RETURN"))
    private void vantix$note(EnumSet<Goal.Flag> flags, CallbackInfo ci) {
        int n = 0;
        for (Goal.Flag f : flags) n |= 1 << f.ordinal();
        vantix$controls = (byte) n;
    }
}
