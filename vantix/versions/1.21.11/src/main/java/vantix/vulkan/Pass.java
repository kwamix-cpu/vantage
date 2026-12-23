package vantix.vulkan;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.jspecify.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryUtil;
import vantix.terrain.Many;

import java.nio.IntBuffer;
import java.util.Collection;
import java.util.function.Supplier;

/** The game drawing to one picture. */
final class Pass implements RenderPass, Many {
    private final Commands commands;
    private final Draws draws;
    private boolean closed;

    Pass(Commands commands, Draws draws) {
        this.commands = commands;
        this.draws = draws;
    }

    private void open() { if (closed) throw new IllegalStateException("Can't use a closed render pass"); }

    @Override public void pushDebugGroup(Supplier<String> name) { open(); }

    @Override public void popDebugGroup() { open(); }

    @Override public void setPipeline(RenderPipeline pipeline) {
        open();
        draws.pipe(pipeline);
    }

    @Override public void bindTexture(String name, @Nullable GpuTextureView view, @Nullable GpuSampler sampler) {
        open();
        draws.texture(name, sampler == null ? null : (View) view, (Look) sampler);
    }

    @Override public void setUniform(String name, GpuBuffer buffer) {
        open();
        draws.buffer(name, buffer.slice());
    }

    @Override public void setUniform(String name, GpuBufferSlice part) {
        open();
        draws.buffer(name, part);
    }

    @Override public void enableScissor(int x, int y, int width, int height) {
        open();
        draws.area(x, y, width, height);
    }

    @Override public void disableScissor() {
        open();
        draws.whole();
    }

    @Override public void setVertexBuffer(int slot, GpuBuffer buffer) {
        open();
        if (slot != 0) throw new IllegalArgumentException("Vertex buffer slot is out of range: " + slot);
        draws.corners(buffer);
    }

    @Override public void setIndexBuffer(GpuBuffer buffer, VertexFormat.IndexType type) {
        open();
        draws.indices(buffer, type);
    }

    @Override public void drawIndexed(int corner, int first, int count, int copies) {
        open();
        draws.draw(corner, first, count, copies);
    }

    @Override
    public <T> void drawMultipleIndexed(Collection<Draw<T>> all, @Nullable GpuBuffer indices, VertexFormat.@Nullable IndexType type, Collection<String> own, T about) {
        open();
        if (type == null) type = VertexFormat.IndexType.SHORT;
        UniformUploader to = draws::buffer;
        for (Draw<T> d : all) {
            draws.indices(d.indexBuffer() == null ? indices : d.indexBuffer(), d.indexType() == null ? type : d.indexType());
            draws.corners(d.vertexBuffer());
            if (d.uniformUploaderConsumer() != null) d.uniformUploaderConsumer().accept(about, to);
            draws.draw(0, d.firstIndex(), d.indexCount(), 1);
        }
    }

    @Override public void draw(int first, int count) {
        open();
        draws.draw(first, count);
    }

    @Override public void vantix$many(@Nullable PointerBuffer firsts, IntBuffer numbers, int count) {
        open();
        draws.many(MemoryUtil.memAddress(numbers), count);
    }

    @Override public boolean vantix$threes() { return true; }

    @Override public void close() {
        if (closed) return;
        closed = true;
        commands.end();
    }
}
