package vantix.compat;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.system.MemoryStack;

import java.util.Map;

/** Hands {@link vantix.look.Wide} its numbers to the graphics card. */
public final class WideGpu {
    private WideGpu() {}

    @SuppressWarnings("unchecked")
    public static void set(Map<String, ?> uniforms, float x, float y, float z, float w) {
        GpuBuffer old;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var data = stack.malloc(16).putFloat(x).putFloat(y).putFloat(z).putFloat(w).flip();
            old = ((Map<String, GpuBuffer>) uniforms).put("Wide", RenderSystem.getDevice().createBuffer(() -> "Vantix wide view", GpuBuffer.USAGE_UNIFORM, data));
        }
        if (old != null) old.close();
    }
}
