package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** An item frame's place on its wall depends only on the side it hangs on. */
@Mixin(ItemFrameRenderer.class)
public abstract class FrameOffsetMixin {
    @Unique private final Vec3[] vantix$offsets = new Vec3[6];

    @WrapMethod(method = "getRenderOffset(Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;)Lnet/minecraft/world/phys/Vec3;")
    private Vec3 vantix$offset(ItemFrameRenderState frame, Operation<Vec3> work) {
        int side = frame.direction.ordinal();
        Vec3 offset = vantix$offsets[side];
        return offset != null ? offset : (vantix$offsets[side] = work.call(frame));
    }
}
