package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import vantix.perf.FrameTop;

/** The same slider in Sodium's screen, for players who have Sodium as well. */
@Pseudo
@Mixin(targets = {"net.caffeinemc.mods.sodium.client.gui.SodiumConfigBuilder", "net.caffeinemc.mods.sodium.client.gui.SodiumGameOptionPages"}, remap = false)
public abstract class FrameTopSodiumMixin {
    @ModifyExpressionValue(method = "buildGeneralPage", at = @At(value = "CONSTANT", args = "intValue=260"), remap = false, require = 0)
    private int vantix$most(int sodium) { return FrameTop.NONE; }

    @ModifyExpressionValue(method = {"lambda$general$19", "lambda$general$20"}, at = @At(value = "CONSTANT", args = "intValue=260"), remap = false, require = 0)
    private static int vantix$mostToo(int sodium) { return FrameTop.NONE; }
}
