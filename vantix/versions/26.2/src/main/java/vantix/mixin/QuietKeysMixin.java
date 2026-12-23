package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Overlay;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.hud.QuietLoad;

/** The game isn't paused and its keys go on working while packs load quietly. */
@Mixin(Gui.class)
public abstract class QuietKeysMixin {
    @ModifyExpressionValue(method = {"isPausing", "handleKeybinds"}, at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/Gui;overlay:Lnet/minecraft/client/gui/screens/Overlay;", opcode = Opcodes.GETFIELD))
    private Overlay vantix$through(Overlay o) { return QuietLoad.inTheWay(o); }
}
