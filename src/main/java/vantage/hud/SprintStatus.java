package vantage.hud;

import net.minecraft.client.gui.Font;
import vantage.config.BoolOption;
import vantage.config.Prefs;
import vantage.compat.Gfx;
import vantage.tweaks.Tweaks;
import vantage.ui.Theme;

/**
 * Toggle Sprint (1.3.4-beta.13, Sprint status before): the toggle sprint and sneak settings, and a small HUD
 * chip with what you're doing and how, like "[Sprinting Toggled]": a dot (accent when toggled, amber when the key
 * is held), the action and the mode after it. Idea from PolySprint; written for Vantage.
 */
public final class SprintStatus extends HudModule {
    // 1.3.14
    final vantage.config.BoolOption mode = own(new vantage.config.BoolOption("hud.sprint.mode", "How it is held", "Also write Toggled or Key held", true));
    final vantage.config.BoolOption dot = own(new vantage.config.BoolOption("hud.sprint.dot", "Dot", "The coloured dot in front", true));
    final vantage.config.ColorOption textColor = own(new vantage.config.ColorOption("hud.sprint.textColor", "Text colour", "The colour of Sprinting", 0xFFFFFFFF, true), () -> !oneColour.on());
    final vantage.config.BoolOption hideSprint = own(new vantage.config.BoolOption("hud.sprint.onlyToggled", "Only when toggled", "Hide it while you hold the key yourself", false));

    SprintStatus() {
        super("sprint", "Toggle Sprint", "Sprint and sneak without holding the key, and what you're doing on screen", false, 7, 0, -62, false, 0);
        textLook();
        textPlace();
        own(Prefs.Tweaks.TOGGLE_SPRINT);
        own(Prefs.Tweaks.TOGGLE_SNEAK);
        own(Prefs.Tweaks.SNEAK_OFF_FLYING);
    }

    @Override public Theme.Icon icon() { return Theme.Icon.MOVE; }

    /** "Sprinting (toggled)" as {"Sprinting", "toggled"}; no second part for "Riding". */
    private static String[] split(String s) {
        int i = s.indexOf(" (");
        return i < 0 ? new String[]{s, null} : new String[]{s.substring(0, i), s.substring(i + 2, s.length() - 1)};
    }

    /** "Key held" from "key held". Each word is drawn on its own, so the owner can rename it (HUD text). */
    private static String cap(String m) { return m.substring(0, 1).toUpperCase() + m.substring(1); }

    /** The words as drawn: [, the action, the mode, ]. One space between the action and the mode. */
    private int textWidth(Font f, String action, String mode) {
        int w = Theme.width(f, action);
        if (mode != null && this.mode.on()) w += Theme.width(f, " ") + Theme.width(f, cap(mode));
        return w + bracketsWidth(f);
    }

    @Override public int width(Font f) {
        String s = inMenu() ? "Sprinting (toggled)" : Tweaks.movementState();
        if (fits() && s != null) {
            String[] parts = split(s);
            return textWidth(f, parts[0], parts[1]) + pad();
        }
        return Math.max(textWidth(f, "Sprinting", "key held"), textWidth(f, "Sneaking", "toggled")) + pad();
    }

    @Override public int height(Font f) { return 14; }

    @Override public boolean active() {
        String s = Tweaks.movementState();
        return s != null && (!hideSprint.on() || s.contains("toggled"));
    }

    private int pad() { return dot.on() ? 18 : 10; }

    @Override public void draw(Gfx g, Font f, boolean p) {
        String s = p ? "Sprinting (toggled)" : Tweaks.movementState();
        if (s == null) return;
        String[] parts = split(s);
        int w = Math.max(fits() ? 0 : width(f), textWidth(f, parts[0], parts[1]) + pad());
        panel(g, w, 14, false);
        String mode = parts[1] == null ? "" : parts[1];
        int dotCol = mode.contains("toggled") ? highlight() : mode.contains("held") ? Theme.WARN : labelCol();
        int lead = dot.on() ? 8 : 0, x = textX(w, lead + textWidth(f, parts[0], parts[1]), 5);
        if (dot.on()) Theme.dot(g, x + 2, 7, 2, dotCol);
        boolean one = oneColour.on();
        int words = one ? highlight() : textColor.argb(), how = one ? words : Theme.mix(dotCol, 0xFFFFFFFF, 0.35f);
        boolean second = parts[1] != null && this.mode.on();
        x = piece(g, f, open(), x + lead, 3, words);
        x = piece(g, f, parts[0], x, 3, words);
        if (second) x = piece(g, f, cap(mode), x + Theme.width(f, " "), 3, how);
        piece(g, f, close(), x, 3, second ? how : words);
    }
}
