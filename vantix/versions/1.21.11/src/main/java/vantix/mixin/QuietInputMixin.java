package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.Overlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.hud.QuietLoad;

/** Mouse and keyboard go on working while packs load quietly. */
@Mixin({KeyboardHandler.class, MouseHandler.class})
public abstract class QuietInputMixin {
    @ModifyExpressionValue(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getOverlay()Lnet/minecraft/client/gui/screens/Overlay;"))
    private Overlay vantix$through(Overlay o) { return QuietLoad.inTheWay(o); }
}
