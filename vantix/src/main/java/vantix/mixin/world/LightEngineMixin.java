package vantix.mixin.world;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.world.level.lighting.LightEngine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.world.light.Spread;
import vantix.world.light.Together;

/** Light spreads with {@link Spread} instead of the game's own loops. */
@Mixin(LightEngine.class)
abstract class LightEngineMixin implements Together.Side {
    @Shadow @Final private LongOpenHashSet blockNodesToCheck;
    @Unique private Spread vantix$spread;

    @Unique
    private Spread vantix$spread() {
        Spread s = vantix$spread;
        return s != null ? s : (vantix$spread = new Spread((LightEngine<?, ?>) (Object) this));
    }

    /**
     * @author KwamiX
     * @reason see {@link Spread}
     */
    @Overwrite
    private int propagateIncreases() { return vantix$spread().increase(); }

    /**
     * @author KwamiX
     * @reason see {@link Spread}
     */
    @Overwrite
    private int propagateDecreases() { return vantix$spread().decrease(); }

    /**
     * @author KwamiX
     * @reason see {@link Spread}
     */
    @Overwrite
    protected void enqueueDecrease(long node, long entry) { vantix$spread().addDown(node, entry); }

    /**
     * @author KwamiX
     * @reason see {@link Spread}
     */
    @Overwrite
    protected void enqueueIncrease(long node, long entry) { vantix$spread().addUp(node, entry); }

    @Override
    public int vantix$waiting() {
        Spread s = vantix$spread;
        return blockNodesToCheck.size() + (s == null ? 0 : s.up.size() + s.down.size());
    }

    @ModifyReturnValue(method = "hasLightWork", at = @At("RETURN"))
    private boolean vantix$work(boolean work) {
        Spread s = vantix$spread;
        return work || s != null && !(s.up.isEmpty() && s.down.isEmpty());
    }

    @Inject(method = "clearChunkCache", at = @At("TAIL"))
    private void vantix$close(CallbackInfo ci) { if (vantix$spread != null) vantix$spread.close(); }
}
