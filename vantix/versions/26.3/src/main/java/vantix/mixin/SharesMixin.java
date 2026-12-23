package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.QuadParticleGroup;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.ParticleGroupRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import vantix.particle.Shares;

/** See {@link Shares}. */
@Mixin(QuadParticleGroup.class)
public abstract class SharesMixin {
    @Shadow @Final private ParticleRenderType particleType;
    @Unique private Shares vantix$shares;

    @WrapMethod(method = "extractRenderState")
    private ParticleGroupRenderState vantix$share(Frustum view, Camera camera, float partial, Operation<ParticleGroupRenderState> alone) {
        QuadParticleGroup group = (QuadParticleGroup) (Object) this;
        if (!Shares.worthIt(group)) return alone.call(view, camera, partial);
        if (vantix$shares == null) vantix$shares = new Shares(group, particleType);
        boolean together = vantix$shares.now();
        long start = System.nanoTime();
        ParticleGroupRenderState all = together ? vantix$shares.extract(view, camera, partial) : alone.call(view, camera, partial);
        vantix$shares.took(together, System.nanoTime() - start);
        return all;
    }
}
