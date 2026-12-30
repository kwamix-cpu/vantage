package vantage.tweaks;

import net.minecraft.network.chat.TextColor;

/** Minecraft's text colours have no opacity: this one is put on the colour itself and applied where its letters are drawn. */
public interface SeeThrough {
    /** 0 is Minecraft's own: as solid as the text around it. */
    int vantage$alpha();

    void vantage$alpha(int alpha);

    static TextColor of(int argb) {
        TextColor c = TextColor.fromRgb(argb & 0xFFFFFF);
        if (argb >>> 24 < 255 && (Object) c instanceof SeeThrough s) s.vantage$alpha(argb >>> 24);
        return c;
    }

    /** The colour letters are drawn in, fainter by the opacity on their text colour. */
    static int apply(int argb, TextColor from) {
        int a = (Object) from instanceof SeeThrough s ? s.vantage$alpha() : 0;
        return a == 0 ? argb : vantage.ui.Theme.fade(argb, a / 255f);
    }
}
