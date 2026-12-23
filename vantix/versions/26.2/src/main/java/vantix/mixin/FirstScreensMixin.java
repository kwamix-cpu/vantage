package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.authlib.yggdrasil.ProfileResult;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Before the title screen, the game waits for an answer about your account, which can take seconds on a bad connection. It's only used when it's there already. */
@Mixin(Gui.class)
public abstract class FirstScreensMixin {
    @WrapOperation(method = "addInitialScreens", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getProfileResult()Lcom/mojang/authlib/yggdrasil/ProfileResult;"))
    private ProfileResult vantix$ifThere(Minecraft mc, Operation<ProfileResult> wait) {
        return mc.profileFuture.isDone() ? wait.call(mc) : null;
    }
}
