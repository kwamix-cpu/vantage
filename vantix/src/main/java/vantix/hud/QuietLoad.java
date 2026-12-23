package vantix.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Overlay;
import vantix.compat.Mc;
import vantix.config.Looks;

/** Resource packs load behind the game or menu you're in, with a thin bar on top in place of the full red screen. */
public interface QuietLoad {
    boolean vantix$quiet();

    /** Not when the game starts: then there's nothing to show behind it. */
    static boolean wanted() {
        return Looks.Screen.QUIET_LOAD.on() && (Minecraft.getInstance().level != null || Mc.screen() != null);
    }

    /** What mouse and keys should see: a quiet loading screen isn't in their way. */
    static Overlay inTheWay(Overlay o) { return o instanceof QuietLoad q && q.vantix$quiet() ? null : o; }
}
