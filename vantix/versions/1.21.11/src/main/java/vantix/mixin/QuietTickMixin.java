package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Overlay;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.hud.QuietLoad;

/** The game isn't paused and its keys go on working while packs load quietly. */
@Mixin(Minecraft.class)
public abstract class QuietTickMixin {
    private static final String OVERLAY = "Lnet/minecraft/client/Minecraft;overlay:Lnet/minecraft/client/gui/screens/Overlay;";

    @ModifyExpressionValue(method = {"runTick", "handleKeybinds"}, at = @At(value = "FIELD", target = OVERLAY, opcode = Opcodes.GETFIELD))
    private Overlay vantix$through(Overlay o) { return QuietLoad.inTheWay(o); }

    // the first two tick the loading screen itself
    @ModifyExpressionValue(method = "tick", at = @At(value = "FIELD", target = OVERLAY, opcode = Opcodes.GETFIELD, ordinal = 2))
    private Overlay vantix$keys(Overlay o) { return QuietLoad.inTheWay(o); }
}
