package vantix.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.input.Latency;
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

    /** The second look comes after the frame went to the screen, so the wait belongs right before it. */
    @Inject(method = "flipFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;pollEvents()V", ordinal = 1))
    private static void vantix$frame(CallbackInfo ci) {
        int fps = Minecraft.getInstance().getFramerateLimitTracker().getFramerateLimit();
        Latency.frame(fps < 260 ? fps : 0);
    }

    @Inject(method = "limitDisplayFPS", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwWaitEventsTimeout(D)V", remap = false))
    private static void vantix$wait(int fps, CallbackInfo ci) {
        vantix$readMouse();
    }
}
