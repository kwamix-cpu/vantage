package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.textures.GpuTexture;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import vantix.still.Shaders;

/** The game wipes the whole picture at the start of a frame, and again before it draws the world. In a world, the second time is enough. */
@Mixin(GameRenderer.class)
public abstract class FirstClearMixin {
    @Shadow @Final private Minecraft minecraft;

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/CommandEncoder;clearColorAndDepthTextures(Lcom/mojang/blaze3d/textures/GpuTexture;Lorg/joml/Vector4fc;Lcom/mojang/blaze3d/textures/GpuTexture;D)V"))
    private void vantix$once(CommandEncoder gpu, GpuTexture picture, Vector4fc color, GpuTexture depth, double far, Operation<Void> wipe, DeltaTracker time, boolean world) {
        if (!world || minecraft.level == null || !minecraft.isGameLoadFinished() || Shaders.there()) wipe.call(gpu, picture, color, depth, far);
    }
}
