package vantix.mixin.vk;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import vantix.start.NoShaders;
import vantix.vulkan.Gpu;

/** Picking shaders with Vulkan. See {@link NoShaders}. */
@Mixin(Minecraft.class)
public abstract class IrisScreenMixin {
    @Shadow public @Nullable Screen screen;

    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private @Nullable Screen vantix$say(@Nullable Screen next) {
        return next != null && Gpu.now() != null && next.getClass().getName().equals("net.irisshaders.iris.gui.screen.ShaderPackScreen") ? NoShaders.screen(screen) : next;
    }
}
