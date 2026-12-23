package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.gizmos.Gizmos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.draw.GizmoList;

/** Puts the list from before back when a part of the frame is done with its own. See {@link GizmoList}. */
@Mixin(Gizmos.TemporaryCollection.class)
public abstract class GizmoScopeMixin {
    @WrapOperation(method = "close", at = @At(value = "INVOKE", target = "Ljava/lang/ThreadLocal;set(Ljava/lang/Object;)V"))
    private void vantix$back(ThreadLocal<?> own, Object list, Operation<Void> set) {
        set.call(own, list);
        if (RenderSystem.isOnRenderThread()) GizmoList.now = list;
    }
}
