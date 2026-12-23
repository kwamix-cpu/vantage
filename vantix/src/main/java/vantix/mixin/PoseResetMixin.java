package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/** Every mob puts all parts of its model back in place before it's posed. A plain array walks them without making a walker each time. */
@Mixin(Model.class)
public abstract class PoseResetMixin {
    @Unique private ModelPart[] vantix$parts;

    @WrapOperation(method = "resetPose", at = @At(value = "INVOKE", target = "Ljava/util/List;iterator()Ljava/util/Iterator;"))
    private Iterator<ModelPart> vantix$reset(List<ModelPart> all, Operation<Iterator<ModelPart>> walk) {
        ModelPart[] parts = vantix$parts;
        if (parts == null) vantix$parts = parts = all.toArray(new ModelPart[0]);
        for (ModelPart p : parts) p.resetPose();
        return Collections.emptyIterator();
    }
}
