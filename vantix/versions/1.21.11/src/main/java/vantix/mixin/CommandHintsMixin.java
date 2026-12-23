package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.brigadier.suggestion.Suggestions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.CommandSuggestions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.concurrent.CompletableFuture;

/**
 * Some mods find what a command can go on with on another thread. The list on the screen was then changed while it's
 * drawn, which crashes, or showed the answer to something typed before.
 */
@Mixin(CommandSuggestions.class)
public abstract class CommandHintsMixin {
    @Shadow private CompletableFuture<Suggestions> pendingSuggestions;

    @WrapOperation(method = "updateCommandInfo", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;thenRun(Ljava/lang/Runnable;)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<Void> vantix$here(CompletableFuture<?> found, Runnable show, Operation<CompletableFuture<Void>> then) {
        return then.call(found, (Runnable) () -> vantix$show(found, show));
    }

    @Unique private void vantix$show(CompletableFuture<?> found, Runnable show) {
        Runnable current = () -> { if (pendingSuggestions == found) show.run(); };
        Minecraft mc = Minecraft.getInstance();
        if (mc.isSameThread()) current.run();
        else mc.execute(current);
    }
}
