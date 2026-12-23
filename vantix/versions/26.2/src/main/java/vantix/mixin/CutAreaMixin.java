package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.systems.RenderPass;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Drawing to a part of a picture and cutting that off further down was refused, because the game forgot where the part starts. */
@Mixin(RenderPass.class)
public abstract class CutAreaMixin {
    @Shadow @Final private RenderPass.RenderArea renderArea;

    @ModifyExpressionValue(method = "enableScissor", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass$RenderArea;height()I"))
    private int vantix$from(int height) { return renderArea.y() + height; }
}
