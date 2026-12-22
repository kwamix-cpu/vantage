package vantage.mixin;

import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.network.chat.numbers.NumberFormat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.config.Prefs;

/** Hides the red numbers on the sidebar scoreboard (Tweaks page). */
@Mixin(Hud.class)
public abstract class ScoreboardMixin {
    @ModifyVariable(method = "displayScoreboardSidebar", at = @At("STORE"), require = 0)
    private NumberFormat vantage$hideScores(NumberFormat format) {
        return Prefs.Tweaks.HIDE_SCORES.on() ? BlankFormat.INSTANCE : format;
    }

    /** 1.3.14: hide the whole sidebar, always or during fights, or let the HUD's Scoreboard draw it. */
    @Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$hideSidebar(net.minecraft.client.gui.GuiGraphicsExtractor g, net.minecraft.world.scores.Objective objective, CallbackInfo ci) {
        if (Prefs.Tweaks.HIDE_SCOREBOARD.on() || (Prefs.Tweaks.HIDE_SCOREBOARD_FIGHT.on() && vantage.combat.FightTracker.active())
                || vantage.hud.Hud.SCOREBOARD.take(objective)) ci.cancel();
    }
}
