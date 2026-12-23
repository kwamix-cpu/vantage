package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.components.debug.DebugEntryFps;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.perf.FrameTop;

/** The debug screen calls it no limit from the same number on. */
@Mixin(DebugEntryFps.class)
public abstract class FrameTopLabelMixin {
    @ModifyExpressionValue(method = "display", at = @At(value = "CONSTANT", args = "intValue=260"))
    private int vantix$none(int game) { return FrameTop.NONE; }
}
