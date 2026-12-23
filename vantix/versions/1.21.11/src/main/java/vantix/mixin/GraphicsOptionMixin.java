package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.start.Ask;

import java.util.Arrays;

/** The option for Vulkan and OpenGL, where newer versions of the game have it. */
@Mixin(VideoSettingsScreen.class)
public abstract class GraphicsOptionMixin {
    @ModifyReturnValue(method = "displayOptions", at = @At("RETURN"))
    private static OptionInstance<?>[] vantix$with(OptionInstance<?>[] all) {
        OptionInstance<?>[] out = Arrays.copyOf(all, all.length + 1);
        out[all.length] = Ask.OPTION;
        return out;
    }
}
