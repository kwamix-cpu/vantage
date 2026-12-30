package vantage.mixin;

import net.minecraft.network.chat.TextColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantage.tweaks.SeeThrough;

/** Room for an opacity on a text colour. */
@Mixin(TextColor.class)
public abstract class TextColorMixin implements SeeThrough {
    @Unique private int vantage$alpha;

    @Override public int vantage$alpha() { return vantage$alpha; }

    @Override public void vantage$alpha(int alpha) { vantage$alpha = alpha; }
}
