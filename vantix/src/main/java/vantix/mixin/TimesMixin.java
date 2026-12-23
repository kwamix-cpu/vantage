package vantix.mixin;

import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantix.look.BigEnough;

/** See {@link BigEnough}. */
@Mixin(SpriteContents.class)
public abstract class TimesMixin implements BigEnough.Times {
    @Unique private int vantix$times = 1;

    @Override public int vantix$times() { return vantix$times; }
    @Override public void vantix$times(int n) { vantix$times = n; }
}
