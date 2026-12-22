package vantage.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.compat.Gfx;
import vantage.ui.GameScreens;
import vantage.ui.Skin;

/** Asks {@link Skin} for its version of each picture the game is about to draw in its interface. */
@Mixin(GuiGraphicsExtractor.class)
public abstract class SkinMixin {
    @Inject(method = "blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$sprite(RenderPipeline p, Identifier id, int x, int y, int w, int h, int color, CallbackInfo ci) {
        if (Skin.sprite(new Gfx((GuiGraphicsExtractor) (Object) this), id, x, y, w, h, color)) ci.cancel();
    }

    /** Part of a picture: the filled part of a bar. */
    @Inject(method = "blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIIIIIII)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$part(RenderPipeline p, Identifier id, int sw, int sh, int u, int v, int x, int y, int w, int h, int color, CallbackInfo ci) {
        if (id.getPath().endsWith("_progress") && !id.getPath().startsWith("container/")
                && Skin.sprite(new Gfx((GuiGraphicsExtractor) (Object) this), id, x, y, w, h, color)) ci.cancel();
    }

    @Inject(method = "innerBlit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIIFFFFI)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$leaveOut(RenderPipeline p, Identifier id, int x0, int x1, int y0, int y1, float u0, float u1, float v0, float v1, int color, CallbackInfo ci) {
        if (Skin.texture(id) == Skin.NOTHING) ci.cancel();
    }

    @ModifyVariable(method = "innerBlit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIIFFFFI)V", at = @At("HEAD"), argsOnly = true, require = 0)
    private Identifier vantage$texture(Identifier id) {
        Identifier ours = Skin.texture(id);
        return ours == null || ours == Skin.NOTHING ? id : ours;
    }

    @ModifyVariable(method = "fill(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;IIIII)V", at = @At("HEAD"), argsOnly = true, ordinal = 4, require = 0)
    private int vantage$fill(int color) { return Skin.tint ? Skin.fill(color) : color; }

    @Inject(method = "fill(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;IIIII)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$popup(RenderPipeline p, int x1, int y1, int x2, int y2, int color, CallbackInfo ci) {
        if (Skin.popup(new Gfx((GuiGraphicsExtractor) (Object) this), x1, y1, x2, y2, color)) ci.cancel();
    }

    @ModifyVariable(method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V", at = @At("HEAD"), argsOnly = true, ordinal = 2, require = 0)
    private int vantage$text(int color) { return Skin.text(color); }

    @Inject(method = "centeredText(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$title(Font f, Component text, int x, int y, int color, CallbackInfo ci) {
        if (GameScreens.titleShown(text, y)) ci.cancel();
    }
}
