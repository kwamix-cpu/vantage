package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.textures.GpuTexture;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import vantix.still.Shaders;

/** The game wipes the whole picture at the start of a frame, and again before it draws the world. In a world, the second time is enough. */
@Mixin(GameRenderer.class)
public abstract class FirstClearMixin {
    @Shadow @Final private GameRenderState gameRenderState;

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;clearColorAndDepthTextures(Lcom/mojang/renderpearl/api/textures/GpuTexture;Lorg/joml/Vector4fc;Lcom/mojang/renderpearl/api/textures/GpuTexture;D)V"))
    private void vantix$once(CommandEncoder gpu, GpuTexture picture, Vector4fc color, GpuTexture depth, double far, Operation<Void> wipe) {
        if (!gameRenderState.shouldRenderLevel || Shaders.there()) wipe.call(gpu, picture, color, depth, far);
    }
}
