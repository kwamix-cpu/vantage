package vantix.compat;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

/** The world as it's put on the screen, but with everything at the far end of what can be seen. */
public final class FarView {
    private FarView() {}

    private static @Nullable ProjectionMatrixBuffer buffer;
    private static @Nullable GpuBufferSlice view;

    public static void set(Matrix4fc from) {
        if (buffer == null) buffer = new ProjectionMatrixBuffer("vantix far");
        // The far end is 0 here, and -1 on graphics drivers that count from -1.
        boolean zero = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
        float w = zero ? 1e-6f : 2e-6f - 1;
        view = buffer.getBuffer(new Matrix4f(from).m02(from.m03() * w).m12(from.m13() * w).m22(from.m23() * w).m32(from.m33() * w));
    }

    public static void use() { RenderSystem.setProjectionMatrix(view, ProjectionType.PERSPECTIVE); }
}
