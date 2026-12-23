package vantix.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.particle.SingleQuadParticle;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The game makes a new turn for every particle in every frame, only to read its four numbers. */
@Mixin(SingleQuadParticle.class)
public abstract class ParticleTurnMixin {
    @Unique private static final Quaternionf vantix$TURN = new Quaternionf();

    @Redirect(method = "extract", at = @At(value = "NEW", target = "()Lorg/joml/Quaternionf;"))
    private Quaternionf vantix$same() { return RenderSystem.isOnRenderThread() ? vantix$TURN.identity() : new Quaternionf(); }
}
