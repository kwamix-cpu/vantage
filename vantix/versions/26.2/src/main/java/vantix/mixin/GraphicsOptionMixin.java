package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.PreferredGraphicsApi;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.start.Ask;
import vantix.start.Graphics;

/** The option for Vulkan and OpenGL: when it's changed, and why there may be no Vulkan. */
@Mixin(Options.class)
public abstract class GraphicsOptionMixin {
    @Shadow private PreferredGraphicsApi preferredGraphicsBackendFromStartup;

    @Shadow public abstract OptionInstance<PreferredGraphicsApi> preferredGraphicsBackend();

    @Inject(method = "<init>", at = @At("TAIL"))
    private void vantix$read(CallbackInfo ci) {
        if (Graphics.again != null) {
            // the game was last played with an older version, which doesn't keep it
            preferredGraphicsBackend().set(Graphics.again.equals("vulkan") ? PreferredGraphicsApi.VULKAN : PreferredGraphicsApi.OPENGL);
            preferredGraphicsBackendFromStartup = preferredGraphicsBackend().get();
        }
        Graphics.saw(preferredGraphicsBackend().get().getSerializedName());
    }

    @Inject(method = "save", at = @At("HEAD"))
    private void vantix$saved(CallbackInfo ci) { Graphics.saved(preferredGraphicsBackend().get().getSerializedName()); }

    @ModifyExpressionValue(method = "lambda$new$8", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;GRAPHICS_API_TOOLTIP_VULKAN:Lnet/minecraft/network/chat/Component;"))
    private Component vantix$why(Component about) { return Ask.why(about); }
}
