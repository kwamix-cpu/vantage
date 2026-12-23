package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.block.model.ItemModelGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.look.BigEnough;

/** An item is as thick as one pixel of its texture. For a texture that was made bigger, that's a pixel of the one in the pack: see {@link BigEnough}. */
@Mixin(ItemModelGenerator.class)
public abstract class ItemEdgesMixin {
    @WrapOperation(method = {"getSideFaces", "createSideElements"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/SpriteContents;width()I"))
    private static int vantix$wide(SpriteContents s, Operation<Integer> width) { return width.call(s) / ((BigEnough.Times) s).vantix$times(); }

    @WrapOperation(method = {"getSideFaces", "createSideElements"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/SpriteContents;height()I"))
    private static int vantix$high(SpriteContents s, Operation<Integer> height) { return height.call(s) / ((BigEnough.Times) s).vantix$times(); }

    @WrapOperation(method = "isTransparent", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/SpriteContents;isTransparent(III)Z"))
    private static boolean vantix$clear(SpriteContents s, int frame, int x, int y, Operation<Boolean> clear, @Local(argsOnly = true, ordinal = 3) int width) {
        int n = width == s.width() ? 1 : ((BigEnough.Times) s).vantix$times();
        return clear.call(s, frame, x * n, y * n);
    }
}
