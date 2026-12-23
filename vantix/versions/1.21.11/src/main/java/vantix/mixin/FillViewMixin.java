package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** While a sheet of textures is filled, the game makes the same view of each texture again for every smaller size. One does for all. */
@Mixin(TextureAtlas.class)
public abstract class FillViewMixin {
    @WrapOperation(method = "uploadInitialContents", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/GpuDevice;createTextureView(Lcom/mojang/blaze3d/textures/GpuTexture;)Lcom/mojang/blaze3d/textures/GpuTextureView;"))
    private GpuTextureView vantix$one(GpuDevice gpu, GpuTexture texture, Operation<GpuTextureView> make, @Share("view") LocalRef<GpuTextureView> last) {
        GpuTextureView view = last.get();
        if (view == null || view.texture() != texture) last.set(view = make.call(gpu, texture));
        return view;
    }
}
