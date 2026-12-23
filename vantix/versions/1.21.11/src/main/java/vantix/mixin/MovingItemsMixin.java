package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiItemRenderState;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.compat.ItemParts;
import vantix.draw.Shine;
import vantix.hud.MovingItems;

import java.util.Map;
import java.util.Set;

/**
 * The pictures of items that move are drawn again only when {@link MovingItems} says so, with their shine laid over them.
 * When the texture with all pictures is full, the places of items that aren't on screen are used again. The game threw
 * all pictures away and drew every item anew, which is felt when going through a long list of items.
 */
@Mixin(GuiRenderer.class)
public abstract class MovingItemsMixin {
    @Shadow @Final GuiRenderState renderState;
    @Shadow @Final private Map<Object, GuiRenderer.AtlasPosition> atlasPositions;
    @Shadow private GpuTexture itemsAtlas;
    @Shadow private GpuTexture itemsAtlasDepth;
    @Shadow private GpuTextureView itemsAtlasView;
    @Shadow private int itemAtlasX;
    @Shadow private int itemAtlasY;

    /** Places whose item isn't on screen any more. */
    @Unique private final LongArrayFIFOQueue vantix$free = new LongArrayFIFOQueue();
    @Unique private boolean vantix$reused;
    @Unique private int vantix$x, vantix$y;

    @Inject(method = "prepareItemElements", at = @At("HEAD"))
    private void vantix$frame(CallbackInfo ci) {
        MovingItems.frame();
        Shine.frame();
    }

    @Inject(method = "calculateAtlasSizeInPixels", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;invalidateItemAtlas()V"), cancellable = true)
    private void vantix$makeRoom(int size, CallbackInfoReturnable<Integer> cir) {
        Set<Object> seen = renderState.getItemModelIdentities();
        int width = itemsAtlas.getWidth(0), row = width / size;
        if (seen.size() > row * row) return;
        atlasPositions.entrySet().removeIf(e -> {
            if (seen.contains(e.getKey())) return false;
            vantix$free.enqueue((long) e.getValue().x << 32 | e.getValue().y);
            return true;
        });
        cir.setReturnValue(width);
    }

    @Inject(method = "invalidateItemAtlas", at = @At("HEAD"))
    private void vantix$gone(CallbackInfo ci) {
        vantix$free.clear();
        MovingItems.forget();
    }

    @Inject(method = "method_71055", at = @At("HEAD"))
    private void vantix$place(CallbackInfo ci, @Local(argsOnly = true) GuiItemRenderState item) {
        vantix$reused = !vantix$free.isEmpty() && item.oversizedItemBounds() == null && !atlasPositions.containsKey(item.itemStackRenderState().getModelIdentity());
        if (!vantix$reused) return;
        vantix$x = itemAtlasX;
        vantix$y = itemAtlasY;
        long at = vantix$free.dequeueLong();
        itemAtlasX = (int) (at >> 32);
        itemAtlasY = (int) at;
    }

    @Inject(method = "method_71055", at = @At("RETURN"))
    private void vantix$placed(CallbackInfo ci) {
        if (!vantix$reused) return;
        vantix$reused = false;
        itemAtlasX = vantix$x;
        itemAtlasY = vantix$y;
    }

    /** The first time it asks is whether the item's picture is drawn anew. */
    @ModifyExpressionValue(method = "method_71055", at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/client/renderer/item/TrackingItemStackRenderState;isAnimated()Z"))
    private boolean vantix$again(boolean moves, @Local GuiRenderer.AtlasPosition at) { return moves && MovingItems.again(at.x, at.y); }

    @WrapOperation(method = "method_71055", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;renderItemToAtlas(Lnet/minecraft/client/renderer/item/TrackingItemStackRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;III)V"))
    private void vantix$draw(GuiRenderer gui, TrackingItemStackRenderState item, PoseStack pose, int x, int y, int size, Operation<Void> draw) {
        if (vantix$reused) {
            RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(itemsAtlas, 0, itemsAtlasDepth, 1, x, itemsAtlas.getHeight(0) - y - size, size, size);
        }
        boolean plain = MovingItems.draws(item, x, y);
        if (plain) ItemParts.shines(item, false);
        try {
            draw.call(gui, item, pose, x, y, size);
        } finally {
            if (plain) ItemParts.shines(item, true);
        }
    }

    /** The shine goes where the game puts letters, which are drawn after all pictures that they lie on. */
    @Inject(method = "submitBlitFromItemAtlas", at = @At("TAIL"))
    private void vantix$shine(GuiItemRenderState item, float u, float v, int size, int all, CallbackInfo ci) {
        int left = Math.round(u * all), top = Math.round(v * all);
        float[] uv = MovingItems.shine(item.itemStackRenderState(), left, all - top);
        if (uv != null) renderState.submitGlyphToCurrentLayer(new Shine(item, itemsAtlasView, uv, left, top, size));
    }
}
