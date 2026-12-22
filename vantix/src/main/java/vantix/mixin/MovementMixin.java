package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import vantix.look.Movement;

@Mixin(SpriteContents.class)
public abstract class MovementMixin {
    @Shadow public abstract Identifier name();

    @ModifyReturnValue(method = "createAnimationState", at = @At("RETURN"))
    private SpriteContents.@Nullable AnimationState vantix$what(SpriteContents.@Nullable AnimationState state) {
        if (state instanceof Movement.Moves m) m.vantix$is(Movement.of(name()));
        return state;
    }
}
