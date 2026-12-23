package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.textures.GpuTexture;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.still.Shaders;

/** The game wipes the whole picture at the start of a frame, and again before it draws the world. In a world, the second time is enough. */
@Mixin(Minecraft.class)
public abstract class FirstClearMixin {
    @WrapOperation(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/CommandEncoder;clearColorAndDepthTextures(Lcom/mojang/blaze3d/textures/GpuTexture;ILcom/mojang/blaze3d/textures/GpuTexture;D)V"))
    private void vantix$once(CommandEncoder gpu, GpuTexture picture, int color, GpuTexture depth, double far, Operation<Void> wipe, boolean world) {
        Minecraft mc = (Minecraft) (Object) this;
        if (!world || mc.noRender || mc.level == null || !mc.isGameLoadFinished() || Shaders.there()) wipe.call(gpu, picture, color, depth, far);
    }
}
