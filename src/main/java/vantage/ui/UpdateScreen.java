package vantage.ui;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import vantage.Vantage;
import vantage.compat.Gfx;
import vantage.compat.Mc;
import vantage.compat.VScreen;
import vantage.remote.Updater;

import java.util.ArrayList;
import java.util.List;

/**
 * A new beta is out: Update or Skip (1.3.17-beta.10). For staff and testers. Esc leaves it for the next time the game starts,
 * Skip hides this beta for good. After Update it says how the download goes.
 */
public final class UpdateScreen extends VScreen {
    private static final int W = 340, PAD = 16, BTN = 22;

    private final Screen parent;
    private final String version;
    private final List<String> notes;
    private boolean took;
    private int x, y, w, h;

    public UpdateScreen(Screen parent) {
        super(Component.literal("Overglow update"));
        this.parent = parent;
        version = Updater.offer();
        notes = Updater.notes();
    }

    /** "1.3.17-beta.10" beside "1.3.17-beta.11" is just "beta.10". */
    static String have(String mine, String next) {
        int a = mine.indexOf('-'), b = next.indexOf('-');
        return a > 0 && b > 0 && mine.substring(0, a).equals(next.substring(0, b)) ? mine.substring(a + 1) : mine;
    }

    private boolean ready() { return took && !Updater.taking() && Updater.state() == Updater.State.READY && Updater.offer() == null; }

    private boolean failed() { return took && !Updater.taking() && Updater.offer() != null; }

    private String[] small() {
        if (took && Updater.taking()) return new String[]{"Downloading...", "You can keep playing, it carries on by itself."};
        if (ready()) return new String[]{"Ready. It installs when you close the game."};
        if (failed()) return new String[]{"That didn't work: " + Updater.problem()};
        if (took) return new String[]{"There's nothing newer any more."};   // taken back a moment ago
        return new String[]{"It installs when you close the game.", "Skip hides it until the next beta."};
    }

    /** What's new, as many lines as there's room for. */
    private List<String> lines(int room) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < notes.size(); i++) {
            List<String> l = Theme.wrap(font, notes.get(i), w - PAD * 2 - 12);
            boolean last = i == notes.size() - 1;
            if (out.size() + l.size() > (last ? room : room - 1)) {
                if (out.size() < room) out.add("+ and " + (notes.size() - i) + " more");
                break;
            }
            for (int j = 0; j < l.size(); j++) out.add((j == 0 ? "-" : " ") + l.get(j));
        }
        return out;
    }

    private int buttonsY() { return y + h - PAD - BTN; }

    private int firstW() { return took ? failed() ? (w - PAD * 2 - 6) * 2 / 3 : w - PAD * 2 : (w - PAD * 2 - 6) * 2 / 3; }

    private boolean two() { return !took || failed(); }

    @Override
    protected void drawBackground(Gfx g, int mx, int my, float delta) {
        drawVanillaBackground(g, mx, my, delta);
        g.fill(0, 0, width, height, 0x90000000);
    }

    @Override
    protected void draw(Gfx g, int mx, int my, float delta) {
        w = Math.min(W, width - 16);
        List<String> small = new ArrayList<>();
        for (String s : small()) small.addAll(Theme.wrap(font, s, w - PAD * 2));
        int fixed = PAD + 34 + 6 + small.size() * 12 + 12 + BTN + PAD;
        List<String> l = lines(Math.max(0, (height - 16 - fixed - 24) / 13));
        h = fixed + (l.isEmpty() ? 0 : 24 + l.size() * 13);
        x = (width - w) / 2;
        y = (height - h) / 2;
        Theme.frame(g, x, y, w, h, 0xFF131A24, Theme.BORDER_HOT);
        int tx = x + PAD, ty = y + PAD;
        Theme.icon(g, Theme.Icon.RESET, tx, ty, Theme.accent());
        Theme.text(g, font, ready() ? "The beta is ready" : "A new beta is out", tx + 13, ty, Theme.TEXT);
        Theme.text(g, font, version, tx, ty + 16, Theme.accentSoft());
        Theme.text(g, font, "you have " + have(Updater.mineNow(), version), tx + Theme.width(font, version) + 7, ty + 16, Theme.DIM);
        g.fill(tx, ty + 29, x + w - PAD, ty + 30, Theme.LINE);
        ty += 40;
        if (!l.isEmpty()) {
            Theme.text(g, font, "WHAT'S NEW", tx, ty - 2, Theme.TEXT);
            ty += 14;
            for (String s : l) {
                if (s.charAt(0) == '-') g.fill(tx + 2, ty + 3, tx + 5, ty + 6, Theme.accent());
                Theme.text(g, font, s.substring(s.charAt(0) == '+' ? 2 : 1), tx + 11, ty, s.charAt(0) == '+' ? Theme.DIM : Theme.LABEL);
                ty += 13;
            }
            ty += 10;
        }
        for (String s : small) {
            Theme.text(g, font, s, tx, ty, failed() ? Theme.WARN : ready() ? Theme.GOOD : Theme.DIM);
            ty += 12;
        }
        int by = buttonsY();
        Widgets.button(g, font, tx, by, firstW(), BTN, !took ? "Update" : failed() ? "Try again" : ready() ? "Done" : "Hide this", null, true, Theme.inside(mx, my, tx, by, firstW(), BTN), true);
        if (two()) Widgets.button(g, font, secondX(), by, secondW(), BTN, took ? "Close" : "Skip", null, false, Theme.inside(mx, my, secondX(), by, secondW(), BTN), true);
    }

    private int secondX() { return x + PAD + firstW() + 6; }

    private int secondW() { return x + w - PAD - secondX(); }

    @Override
    protected boolean onClick(double mx, double my, int button, boolean doubled) {
        if (button != 0) return false;
        int by = buttonsY();
        if (Theme.inside(mx, my, x + PAD, by, firstW(), BTN)) {
            Widget.clickSound();
            if (!took || failed()) {
                took = true;
                Updater.take();
            } else onClose();
            return true;
        }
        if (two() && Theme.inside(mx, my, secondX(), by, secondW(), BTN)) {
            Widget.clickSound();
            if (!took) Updater.skip();
            onClose();
            return true;
        }
        return false;
    }

    @Override public void onClose() { Mc.setScreen(parent); }

    @Override public boolean isPauseScreen() { return parent != null && parent.isPauseScreen(); }
}
