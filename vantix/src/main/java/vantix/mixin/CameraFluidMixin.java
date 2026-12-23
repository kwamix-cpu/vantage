package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.Camera;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game asks several times a frame what the camera is in. The answer stays until the camera is placed again, which is every frame. */
@Mixin(Camera.class)
public abstract class CameraFluidMixin {
    @Unique private FogType vantix$in;

    @WrapMethod(method = "getFluidInCamera")
    private FogType vantix$once(Operation<FogType> look) {
        FogType in = vantix$in;
        return in != null ? in : (vantix$in = look.call());
    }

    @Inject(method = {"setPosition(Lnet/minecraft/world/phys/Vec3;)V", "setRotation(FF)V", "reset"}, at = @At("HEAD"))
    private void vantix$moved(CallbackInfo ci) { vantix$in = null; }
}
