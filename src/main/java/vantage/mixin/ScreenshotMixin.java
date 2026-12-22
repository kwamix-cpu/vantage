package vantage.mixin;

import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import vantage.tweaks.Screenshots;

import java.util.function.Consumer;

/** Adds copy, folder and delete to the message after a screenshot. */
@Mixin(Screenshot.class)
public abstract class ScreenshotMixin {
    @ModifyVariable(method = "grab(Ljava/io/File;Ljava/lang/String;Lcom/mojang/blaze3d/pipeline/RenderTarget;ILjava/util/function/Consumer;)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private static Consumer<Component> vantage$buttons(Consumer<Component> game) { return Screenshots.after(game); }
}
