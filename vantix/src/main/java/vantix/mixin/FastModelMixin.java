package vantix.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.model.Models;

import java.util.List;
import java.util.Map;

/** Mob and armour models are drawn by {@link Models}. */
@Mixin(ModelPart.class)
public abstract class FastModelMixin implements Models.Part {
    @Shadow @Final private List<ModelPart.Cube> cubes;
    @Shadow @Final private Map<String, ModelPart> children;
    @Unique private Models.Shape vantix$shape;

    @Override public List<ModelPart.Cube> vantix$cubes() { return cubes; }
    @Override public Map<String, ModelPart> vantix$children() { return children; }
    @Override public Models.Shape vantix$shape() { return vantix$shape; }
    @Override public void vantix$shape(Models.Shape shape) { vantix$shape = shape; }

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V", at = @At("HEAD"), cancellable = true)
    private void vantix$draw(PoseStack poses, VertexConsumer to, int light, int overlay, int color, CallbackInfo ci) {
        if (Models.draw((ModelPart) (Object) this, poses.last(), to, light, overlay, color)) ci.cancel();
    }
}
