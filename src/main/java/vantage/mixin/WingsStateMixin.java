package vantage.mixin;

import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantage.badge.Wings;

@Mixin(AvatarRenderState.class)
public abstract class WingsStateMixin implements Wings.Wearer {
    @Unique private Wings.Worn vantage$wings;

    @Override public Wings.Worn vantage$wings() { return vantage$wings; }

    @Override public void vantage$wings(Wings.Worn w) { vantage$wings = w; }
}
