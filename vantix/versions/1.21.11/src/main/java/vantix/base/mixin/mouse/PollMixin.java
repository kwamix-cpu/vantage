package vantix.base.mixin.mouse;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.input.RawMouse;

/** Reads the mouse's movements before the window looks for input, so that it doesn't find thousands of them. */
@Mixin(RenderSystem.class)
abstract class PollMixin {
    @Unique
    private static void vantix$readMouse() {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.mouseHandler != null && mc.mouseHandler.isMouseGrabbed()) RawMouse.read((RawMouse.Mover) mc.mouseHandler);
    }

    @Inject(method = "pollEvents", at = @At("HEAD"))
    private static void vantix$poll(CallbackInfo ci) {
        vantix$readMouse();
    }

    @Inject(method = "limitDisplayFPS", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwWaitEventsTimeout(D)V", remap = false))
    private static void vantix$wait(int fps, CallbackInfo ci) {
        vantix$readMouse();
    }
}
