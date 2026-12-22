package vantix.base.mixin.memory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.memory.Leaving;

/** Lets go of a world's chunks when leaving it, even if something still holds on to the world. */
@Mixin(Minecraft.class)
abstract class LeaveWorldMixin {
    @Shadow public ClientLevel level;

    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD, target = "Lnet/minecraft/client/Minecraft;level:Lnet/minecraft/client/multiplayer/ClientLevel;"))
    private void vantix$leave(Screen next, boolean keepPacks, boolean stopSounds, CallbackInfo ci) {
        if (level != null) {
            ((Leaving.World) level.getChunkSource()).vantix$letGo();
            ((LevelTickersAccessor) level).vantix$tickers().clear();
        }
        Leaving.forget();
    }
}
