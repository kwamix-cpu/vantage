package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.gizmos.Gizmos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.draw.GizmoList;

/** See {@link GizmoList}. */
@Mixin(Gizmos.class)
public abstract class GizmoListMixin {
    @WrapOperation(method = "addGizmo", at = @At(value = "INVOKE", target = "Ljava/lang/ThreadLocal;get()Ljava/lang/Object;"))
    private static Object vantix$get(ThreadLocal<?> own, Operation<Object> get) { return RenderSystem.isOnRenderThread() ? GizmoList.now : get.call(own); }

    @WrapOperation(method = "withCollector", at = @At(value = "INVOKE", target = "Ljava/lang/ThreadLocal;set(Ljava/lang/Object;)V"))
    private static void vantix$set(ThreadLocal<?> own, Object list, Operation<Void> set) {
        set.call(own, list);
        if (RenderSystem.isOnRenderThread()) GizmoList.now = list;
    }
}
