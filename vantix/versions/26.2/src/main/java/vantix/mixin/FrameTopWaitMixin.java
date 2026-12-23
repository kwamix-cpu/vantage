package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.perf.FrameTop;

/** The game waits between frames below this number. */
@Mixin(Minecraft.class)
public abstract class FrameTopWaitMixin {
    @ModifyExpressionValue(method = "renderFrame", at = @At(value = "CONSTANT", args = "intValue=260"))
    private int vantix$none(int game) { return FrameTop.NONE; }
}
