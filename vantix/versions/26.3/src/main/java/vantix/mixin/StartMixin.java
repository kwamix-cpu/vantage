package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.device.BackendCreationException;
import com.mojang.renderpearl.api.device.DeviceType;
import com.mojang.renderpearl.api.device.GpuBackend;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanBackend;
import net.minecraft.CrashReport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.PreferredGraphicsApi;
import net.minecraft.client.main.GameConfig;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.start.Ask;
import vantix.start.Graphics;

import java.util.Arrays;
import java.util.Comparator;

/** The start of the game, with Vulkan or OpenGL. See {@link Graphics}. */
@Mixin(Minecraft.class)
public abstract class StartMixin {
    @Shadow @Final public Options options;
    @Shadow private boolean gameLoadFinished;
    /** The game set the option to OpenGL for this start only. */
    @Unique private boolean vantix$once;

    @Unique private void vantix$set(PreferredGraphicsApi api) {
        Graphics.saw(api.getSerializedName());
        options.preferredGraphicsBackend().set(api);
    }

    /** The game turns Vulkan off after any start that didn't finish. */
    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;set(Ljava/lang/Object;)V", ordinal = 0), slice = @Slice(
            from = @At(value = "CONSTANT", args = "stringValue=Detected unexpected shutdown during last game startup: resetting preferred graphics API to Default")))
    private void vantix$broken(OptionInstance<?> option, Object to, Operation<Void> set) {
        if (!Graphics.giveUp()) return;
        Graphics.saw("default");
        set.call(option, to);
    }

    @Inject(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;set(Ljava/lang/Object;)V", ordinal = 0), slice = @Slice(
            from = @At(value = "CONSTANT", args = "stringValue=Detected unexpected shutdown during last game startup: forcing preferred graphics API to OpenGL")))
    private void vantix$plain(CallbackInfo ci) {
        vantix$once = true;
        Graphics.saw("opengl");
    }

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/PreferredGraphicsApi;getBackendsToTry()[Lcom/mojang/renderpearl/api/device/GpuBackend;"))
    private GpuBackend[] vantix$which(PreferredGraphicsApi api, Operation<GpuBackend[]> all, @Local(argsOnly = true) GameConfig config) {
        GpuBackend[] out = all.call(api);
        // still there as the last one, for when nothing else works
        if (Graphics.without && config.game.forcedGraphicsApi == null) Arrays.sort(out, Comparator.comparing(b -> b instanceof VulkanBackend));
        return out;
    }

    @ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/vulkan/VulkanBackend;checkBackendAvailable()Lcom/mojang/renderpearl/api/device/BackendCreationException;"))
    private @Nullable BackendCreationException vantix$tried(@Nullable BackendCreationException not) {
        Ask.tried(not == null ? null : not.getMessage());
        return not;
    }

    @Inject(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;createTitle()Ljava/lang/String;"))
    private void vantix$prepare(CallbackInfo ci) { Ask.prepare(options.preferredGraphicsBackend().get()); }

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuBackend;loadLibrary()V"))
    private void vantix$starting(GpuBackend with, Operation<Void> load) {
        Graphics.starting(with instanceof VulkanBackend);
        load.call(with);
    }

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;initRenderer(Lcom/mojang/renderpearl/api/device/GpuDevice;)V"))
    private GpuDevice vantix$started(GpuDevice device, @Local(argsOnly = true) GameConfig config) {
        if (config.game.forcedGraphicsApi != null || options.preferredGraphicsBackend().get() != PreferredGraphicsApi.VULKAN) return device;
        var about = device.getDeviceInfo();
        String to = Graphics.started("Vulkan".equalsIgnoreCase(about.backendName()), about.type() == DeviceType.INTEGRATED, about.name());
        if (to != null) {
            vantix$set(to.equals("opengl") ? PreferredGraphicsApi.OPENGL : PreferredGraphicsApi.DEFAULT);
            options.save();
        }
        return device;
    }

    @Inject(method = "onGameLoadFinished", at = @At("HEAD"))
    private void vantix$back(CallbackInfo ci) {
        if (vantix$once && options.preferredGraphicsBackend().get() == PreferredGraphicsApi.OPENGL) vantix$set(PreferredGraphicsApi.DEFAULT);
        vantix$once = false;
    }

    @Inject(method = "onGameLoadFinished", at = @At("TAIL"))
    private void vantix$loaded(CallbackInfo ci) { Ask.loaded(); }

    /** A crash that has nothing to do with drawing is no reason to turn Vulkan off. */
    @Inject(method = "saveReport(Ljava/io/File;Lnet/minecraft/CrashReport;I)I", at = @At("HEAD"))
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
