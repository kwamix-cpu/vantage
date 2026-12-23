package vantix.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.CrashReport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.start.Ask;
import vantix.start.Graphics;

/** The start of the game, with Vulkan or OpenGL. See {@link Graphics}. */
@Mixin(Minecraft.class)
public abstract class StartMixin {
    @Shadow @Final public Options options;
    @Shadow private boolean gameLoadFinished;

    @Inject(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;createTitle()Ljava/lang/String;"))
    private void vantix$prepare(CallbackInfo ci) {
        Graphics.starting(Graphics.ours());
        Ask.prepare();
    }

    @Inject(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;applyGraphicsPreset(Lnet/minecraft/client/GraphicsPreset;)V"))
    private void vantix$started(CallbackInfo ci) { Ask.started(); }

    @Inject(method = "onGameLoadFinished", at = @At("TAIL"))
    private void vantix$loaded(CallbackInfo ci) { Ask.loaded(); }

    /** A crash that has nothing to do with drawing is no reason to turn Vulkan off. */
    @Inject(method = "saveReport(Ljava/io/File;Lnet/minecraft/CrashReport;)I", at = @At("HEAD"))
    private static void vantix$crash(CallbackInfoReturnable<Integer> cir, @Local(argsOnly = true) CrashReport report) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.options != null && !Graphics.drawing(report.getException())) vantix$fine(mc.options);
    }

    /** Neither is closing the game while it loads. */
    @Inject(method = "stop", at = @At("HEAD"))
    private void vantix$closed(CallbackInfo ci) { if (!gameLoadFinished && options != null) vantix$fine(options); }

    @Unique private static void vantix$fine(Options options) {
        Graphics.clean();
        options.startedCleanly = true;
        options.save();
    }
}
