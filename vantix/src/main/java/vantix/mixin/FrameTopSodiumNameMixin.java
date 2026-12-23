package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import vantix.perf.FrameTop;

/** The same as {@link FrameTopSodiumLabelMixin} for Sodium versions that have it in an interface. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.gui.options.control.ControlValueFormatter", remap = false)
public interface FrameTopSodiumNameMixin {
    @ModifyExpressionValue(method = "lambda$fpsLimit$2", at = @At(value = "CONSTANT", args = "intValue=260"), remap = false, require = 0)
    private static int vantix$none(int sodium) { return FrameTop.NONE; }
}
