package vantix.speed.mixin.net;

import net.minecraft.util.Crypt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.speed.Decrypt;

import java.security.Key;
import javax.crypto.Cipher;

@Mixin(Crypt.class)
abstract class CryptMixin {
    @Inject(method = "getCipher", at = @At("RETURN"))
    private static void vantix$made(int mode, Key key, CallbackInfoReturnable<Cipher> ci) { Decrypt.made(mode, key, ci.getReturnValue()); }
}
