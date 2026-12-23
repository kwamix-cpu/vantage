package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.draw.Poses;

/** See {@link Poses}. */
@Mixin(SubmitNodeCollection.class)
public abstract class PosesMixin {
    @WrapOperation(method = "submitModel", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack$Pose;copy()Lcom/mojang/blaze3d/vertex/PoseStack$Pose;"))
    private PoseStack.Pose vantix$copy(PoseStack.Pose from, Operation<PoseStack.Pose> make) { return Poses.copy(from); }
}
