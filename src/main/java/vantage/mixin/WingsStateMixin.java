package vantage.mixin;

import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantage.badge.CapeWave;
import vantage.badge.Wings;

@Mixin(AvatarRenderState.class)
public abstract class WingsStateMixin implements Wings.Wearer, CapeWave.Wearer {
    @Unique private Wings.Worn vantage$wings;
    @Unique private boolean vantage$waves;

    @Override public Wings.Worn vantage$wings() { return vantage$wings; }

    @Override public void vantage$wings(Wings.Worn w) { vantage$wings = w; }

    @Override public boolean vantage$waves() { return vantage$waves; }

    @Override public void vantage$waves(boolean on) { vantage$waves = on; }
}
