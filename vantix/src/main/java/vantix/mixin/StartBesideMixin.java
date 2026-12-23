package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.main.Main;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.perf.StartBeside;

import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/** The rules for old worlds and the classes for crash reports are got ready beside the start of the game. See {@link StartBeside}. */
@Mixin(Main.class)
public abstract class StartBesideMixin {
    @WrapOperation(method = "main", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/datafix/DataFixers;optimize(Ljava/util/Set;)Ljava/util/concurrent/CompletableFuture;"))
    private static CompletableFuture<?> vantix$rules(Set<?> types, Operation<CompletableFuture<?>> prepare) {
        return StartBeside.<CompletableFuture<?>>run("old world rules", () -> prepare.call(types)).thenCompose(f -> f.thenApply(Function.identity()));
    }

    @WrapOperation(method = "main", at = @At(value = "INVOKE", target = "Lnet/minecraft/CrashReport;preload()V"))
    private static void vantix$report(Operation<Void> load) { StartBeside.report(load::call); }

    @WrapOperation(method = "main", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;join()Ljava/lang/Object;"))
    private static Object vantix$ready(CompletableFuture<?> rules, Operation<Object> wait) {
        Object done = wait.call(rules);
        StartBeside.reportReady();
        return done;
    }
}
