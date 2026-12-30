package vantage.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.network.chat.TextColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantage.tweaks.SeeThrough;

/** Draws the letters of a see-through text colour see-through. */
@Mixin(targets = "net.minecraft.client.gui.Font$PreparedTextBuilder")
public abstract class TextAlphaMixin {
    @ModifyReturnValue(method = "getTextColor", at = @At("RETURN"), require = 0)
    private int vantage$alpha(int color, @Local(argsOnly = true) TextColor from) { return from == null ? color : SeeThrough.apply(color, from); }
}
