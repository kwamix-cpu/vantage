package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.authlib.yggdrasil.ProfileResult;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Before the title screen, the game waits for an answer about your account, which can take seconds on a bad connection. It's only used when it's there already. */
@Mixin(Minecraft.class)
public abstract class FirstScreensMixin {
    @WrapOperation(method = "addInitialScreens", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;join()Ljava/lang/Object;"))
    private Object vantix$ifThere(CompletableFuture<ProfileResult> answer, Operation<Object> wait) {
        return answer.isDone() ? wait.call(answer) : null;
    }
}
