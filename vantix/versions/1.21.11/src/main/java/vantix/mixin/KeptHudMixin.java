package vantix.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.MappableRingBuffer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.hud.KeptHud;

import java.util.List;
import java.util.Map;

/** Draws the last HUD again when {@link KeptHud} says so, which needs its buffers to stay in use until there is a new one. */
@Mixin(GuiRenderer.class)
public abstract class KeptHudMixin implements KeptHud.Drawer {
    @Shadow @Final private List<?> draws;
    @Shadow @Final private List<?> meshesToDraw;
    @Shadow @Final private Map<VertexFormat, MappableRingBuffer> vertexBuffers;
    @Shadow private void draw(GpuBufferSlice fog) {}

    @Override
    public boolean vantix$whole() {
        for (Object draw : draws) {
            TextureSetup t = ((GuiDrawAccessor) draw).vantix$textures();
            if (gone(t.texure0()) || gone(t.texure1()) || gone(t.texure2())) return false;
        }
        return true;
    }

    /** Whether this is the one that draws the game's own menus and HUD. Other mods may have more of them, whose pictures aren't kept. */
    private boolean vantix$main() { return ((GuiRendererAccessor) Minecraft.getInstance().gameRenderer).vantix$guiRenderer() == (Object) this; }

    private static boolean gone(@Nullable GpuTextureView view) { return view != null && view.isClosed(); }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void vantix$again(GpuBufferSlice fog, CallbackInfo ci) {
        if (!vantix$main()) return;
        if (KeptHud.again()) {
            draw(fog);
            ci.cancel();
        } else if (KeptHud.putAway()) {
            for (MappableRingBuffer b : vertexBuffers.values()) b.rotate();
            draws.clear();
            meshesToDraw.clear();
        }
    }

    @WrapWithCondition(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/MappableRingBuffer;rotate()V"))
    private boolean vantix$keepBuffer(MappableRingBuffer buffer) { return !vantix$main() || !KeptHud.keep(); }

    @WrapWithCondition(method = "render", at = @At(value = "INVOKE", target = "Ljava/util/List;clear()V"))
    private boolean vantix$keepDraws(List<?> list) { return !vantix$main() || !KeptHud.keep(); }

    @Inject(method = "incrementFrameNumber", at = @At("HEAD"), cancellable = true)
    private void vantix$sameFrame(CallbackInfo ci) {
        // the items on it count frames by how often the HUD was made
        if (vantix$main() && KeptHud.again()) ci.cancel();
    }
}
