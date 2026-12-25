package vantage.mixin;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantage.tweaks.TintSpot;

@Mixin(LivingEntityRenderState.class)
public abstract class TintStateMixin implements TintSpot {
    @Unique private int vantage$spot = -1;

    @Override public int vantage$tintSpot() { return vantage$spot; }

    @Override public void vantage$tintSpot(int spot) { vantage$spot = spot; }
}
