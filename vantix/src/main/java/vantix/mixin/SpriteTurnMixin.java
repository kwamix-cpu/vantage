package vantix.mixin;

import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Moving textures that blend between pictures go first and the rest after, so the graphics card doesn't switch back and forth. */
@Mixin(TextureAtlas.class)
public abstract class SpriteTurnMixin {
    @Shadow private List<SpriteContents.AnimationState> animatedTexturesStates;

    @Inject(method = "upload", at = @At("TAIL"))
    private void vantix$turns(CallbackInfo ci) {
        if (animatedTexturesStates.size() < 3) return;
        List<SpriteContents.AnimationState> sorted = new ArrayList<>(animatedTexturesStates);
        sorted.sort(Comparator.comparing(s -> !s.animationInfo.interpolateFrames));
        animatedTexturesStates = List.copyOf(sorted);
    }
}
