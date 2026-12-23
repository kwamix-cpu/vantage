package vantix.mixin.with.gammautils;

import net.minecraft.client.OptionInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import vantix.perf.Brightness;

/** {@link vantix.Fitting} puts the question into what Gamma Utils adds here. */
@Mixin(OptionInstance.class)
public abstract class GammaAskedMixin implements Brightness {
    @Shadow @Final Component caption;
    /** 0 as long as nobody asked, then 1 for yes and 2 for no. */
    @Unique private byte vantix$is;

    @Override public boolean vantix$brightness() {
        if (vantix$is == 0) vantix$is = (byte) (caption.getContents() instanceof TranslatableContents t && t.getKey().equals("options.gamma") ? 1 : 2);
        return vantix$is == 1;
    }
}
