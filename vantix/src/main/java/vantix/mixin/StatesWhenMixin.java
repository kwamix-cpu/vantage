package vantix.mixin;

import net.minecraft.server.Bootstrap;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.perf.StatesAtOnce;

/** The game's blocks exist once fire has asked for them: from then on their states can be prepared, see {@link StatesAtOnce}. */
@Mixin(Bootstrap.class)
public abstract class StatesWhenMixin {
    @Inject(method = "bootStrap", at = @At(value = "FIELD", target = "Lnet/minecraft/server/Bootstrap;isBootstrapped:Z", opcode = Opcodes.PUTSTATIC))
    private static void vantix$collect(CallbackInfo ci) { StatesAtOnce.collect(); }

    @Inject(method = "bootStrap", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/FireBlock;bootStrap()V", shift = At.Shift.AFTER))
    private static void vantix$work(CallbackInfo ci) { StatesAtOnce.work(); }
}
