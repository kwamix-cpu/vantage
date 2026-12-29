package vantage.hud;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import vantage.config.BoolOption;
import vantage.config.ChoiceOption;
import vantage.config.IntOption;
import vantage.ui.Theme;
import vantage.compat.Gfx;

import java.util.ArrayDeque;

/** W, A, S, D, your mouse buttons with their clicks per second, and the space bar, lit while held. */
public final class Keystrokes extends HudModule {
    final BoolOption mouse = own(new BoolOption("hud.keys.mouse", "Mouse buttons", "Show left and right click with their clicks per second", true));
    final BoolOption space = own(new BoolOption("hud.keys.space", "Space bar", "Show the jump key under the others", true));

    // 1.3.13
    final IntOption keySize = own(new IntOption("hud.keys.size", "Key size", "How big each key is", 18, 12, 30, 1, v -> v + " px"));
    final IntOption gap = own(new IntOption("hud.keys.gap", "Gap", "The space between keys", 2, 0, 6, 1, v -> v + " px"));
    final BoolOption mouseCps = own(new BoolOption("hud.keys.cps", "CPS on mouse buttons", "Clicks per second under LMB and RMB", true));
    final ChoiceOption labels = own(new ChoiceOption("hud.keys.labels", "Key labels", "What's written on the keys", 0, "W A S D", "Arrows", "Your keybinds"));
    final IntOption fadeSpeed = own(new IntOption("hud.keys.fade", "Release fade", "How quickly a key goes dark after you let go", 6, 1, 20, 1, v -> v >= 20 ? "Instant" : String.valueOf(v)));
    final vantage.config.ColorOption pressedText = own(new vantage.config.ColorOption("hud.keys.pressedText", "Pressed text colour", "The letter's colour while the key is held", 0xFF0C1219, false));
    final BoolOption sneakKey = own(new BoolOption("hud.keys.sneak", "Sneak and sprint keys", "Two more keys for sneak and sprint", false));

    int K, GAP, W;

    private void dims() {
        K = keySize.i();
        GAP = gap.i();
        W = K * 3 + GAP * 2;
    }

    /** Right clicks in the last second: polled while drawn, since only attack clicks are counted elsewhere. */
    private final ArrayDeque<Long> useClicks = new ArrayDeque<>();
    private boolean useWasDown;
    /** How lit each key is (0..1), so presses fade out instead of blinking. */
    private final float[] glow = new float[9];
    private long lastNanos = System.nanoTime();

    Keystrokes() {
        super("keys", "Keystrokes", "Your movement keys and mouse buttons, lit while you hold them", false, 6, 6, -40, true, 0);
    }

    /** Every key has its own box. */
    @Override protected boolean sizedBackground() { return false; }

    @Override public Theme.Icon icon() { return Theme.Icon.KEYS; }

    // 1.3.14
    final vantage.config.BoolOption move = own(new vantage.config.BoolOption("hud.keys.move", "Movement keys", "Forward, left, back and right", true));
    final vantage.config.ChoiceOption spaceLabel = own(new vantage.config.ChoiceOption("hud.keys.spaceLabel", "Space bar label", "What is on the space bar", 0, "A line", "SPACE", "Nothing"));
    final vantage.config.IntOption spaceH = own(new vantage.config.IntOption("hud.keys.spaceHeight", "Space bar height", "How tall the space bar is", 10, 6, 24, 1, v -> v + " px"));
    final vantage.config.ChoiceOption mouseWords = own(new vantage.config.ChoiceOption("hud.keys.mouseWords", "Mouse labels", "What the mouse buttons are called", 0, "LMB / RMB", "L / R", "Left / Right"));
    final vantage.config.ColorOption keyText = own(new vantage.config.ColorOption("hud.keys.text", "Key text colour", "The letters while the key is up", Theme.TEXT, true));
    final vantage.config.IntOption glowFill = own(new vantage.config.IntOption("hud.keys.fill", "Pressed strength", "How strong the fill of a held key is", 90, 20, 100, 5, v -> v + "%"));

    @Override public int width(Font f) { dims(); return W; }

    @Override public int height(Font f) {
        dims();
        int h = move.on() ? K * 2 + GAP : -GAP;
        if (sneakKey.on()) h += GAP + 10;
        if (mouse.on()) h += GAP + K;
        if (space.on()) h += GAP + spaceH.i();
        return Math.max(10, h);
    }

    @Override public boolean active() { return true; }

    private static boolean down(KeyMapping k) {
        try {
            return k.isDown();
        } catch (Throwable t) {
            return false;
        }
    }

    private int useCps() {
        boolean d = down(Minecraft.getInstance().options.keyUse);
        long now = System.currentTimeMillis();
        if (d && !useWasDown) useClicks.add(now);
        useWasDown = d;
        while (!useClicks.isEmpty() && useClicks.peekFirst() < now - 1000) useClicks.pollFirst();
        return useClicks.size();
    }

    @Override public void draw(Gfx g, Font f, boolean p) {
        dims();
        var o = Minecraft.getInstance().options;
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastNanos) / 1e9f);
        lastNanos = now;
        boolean[] held = p
                ? new boolean[]{true, false, false, false, true, false, false}
                : new boolean[]{down(o.keyUp), down(o.keyLeft), down(o.keyDown), down(o.keyRight), down(o.keyAttack), down(o.keyUse), down(o.keyJump)};
        boolean sn = !p && down(o.keyShift), sp = !p && down(o.keySprint);
        for (int i = 0; i < 7; i++) glow[i] = held[i] ? 1f : fadeSpeed.i() >= 20 ? 0f : Math.max(0f, glow[i] - dt * fadeSpeed.i());
        glow[7] = sn ? 1f : fadeSpeed.i() >= 20 ? 0f : Math.max(0f, glow[7] - dt * fadeSpeed.i());
        glow[8] = sp ? 1f : fadeSpeed.i() >= 20 ? 0f : Math.max(0f, glow[8] - dt * fadeSpeed.i());
        if (p) System.arraycopy(new float[]{1, 0, 0, 0, 1, 0, 0, 0, 0}, 0, glow, 0, 9);

        String[] names = keyNames(o);
        int y = 0;
        if (move.on()) {
            key(g, f, K + GAP, 0, K, K, names[0], glow[0]);
            y = K + GAP;
            key(g, f, 0, y, K, K, names[1], glow[1]);
            key(g, f, K + GAP, y, K, K, names[2], glow[2]);
            key(g, f, (K + GAP) * 2, y, K, K, names[3], glow[3]);
            y += K + GAP;
        }
        if (mouse.on()) {
            int mw = (W - GAP) / 2;
            int l = p ? 12 : HudEvents.cps(), r = p ? 0 : useCps();
            mouseKey(g, f, 0, y, mw, mouseWord(0), l, glow[4]);
            mouseKey(g, f, mw + GAP, y, W - mw - GAP, mouseWord(1), r, glow[5]);
            y += K + GAP;
        }
        if (space.on()) {
            int sh = spaceH.i();
            key(g, f, 0, y, W, sh, spaceLabel.i() == 1 ? "SPACE" : "", glow[6]);
            if (spaceLabel.i() == 0) g.fill(W / 2 - 8, y + sh / 2 - 1, W / 2 + 8, y + sh / 2, glow[6] > 0.5f ? pressedText.argb() : labelCol());
            y += sh + GAP;
        }
        if (sneakKey.on()) {
            int hw = (W - GAP) / 2;
            smallKey(g, f, 0, y, hw, "Sneak", glow[7]);
            smallKey(g, f, hw + GAP, y, W - hw - GAP, "Sprint", glow[8]);
        }
    }

    private String mouseWord(int i) {
        return switch (mouseWords.i()) {
            case 1 -> i == 0 ? "L" : "R";
            case 2 -> i == 0 ? "Left" : "Right";
            default -> i == 0 ? "LMB" : "RMB";
        };
    }

    private void smallKey(Gfx g, Font f, int x, int y, int w, String label, float lit) {
        key(g, f, x, y, w, 10, "", lit);
        int col = Theme.mix(keyText.argb(), pressedText.argb(), lit * 0.85f);
        g.push();
        g.translate(x + w / 2f, y + 2);
        g.scale(0.6f, 0.6f);
        label = vantage.ui.MenuEdits.t(label);
        g.text(f, label, Math.round(-(Theme.width(f, label) - 1) / 2f), 0, col, false);
        g.pop();
    }

    /** What's written on W, A, S and D. */
    private String[] keyNames(net.minecraft.client.Options o) {
        return switch (labels.i()) {
            case 1 -> new String[]{"\u25b2", "\u25c0", "\u25bc", "\u25b6"};
            case 2 -> new String[]{bound(o.keyUp, "W"), bound(o.keyLeft, "A"), bound(o.keyDown, "S"), bound(o.keyRight, "D")};
            default -> new String[]{"W", "A", "S", "D"};
        };
    }

    private static String bound(KeyMapping k, String fallback) {
        String n = vantage.Vantage.keyName(k);
        if (n == null || n.isEmpty()) return fallback;
        return n.length() > 3 ? n.substring(0, 3) : n;
    }

    /** One key: dark glass when up, filled with the module colour (fading) when held. */
    private void key(Gfx g, Font f, int x, int y, int w, int h, String label, float lit) {
        int a = background.on() ? Math.round(opacity.i() * 2.55f) : 0;
        if (a > 0) Theme.frame(g, x, y, w, h, bgColor.isDefault() ? Theme.alpha(Theme.GLASS, a) : slab(), border.on() ? borderColor.argb() : Theme.alpha(0xFFFFFF, 0x22));
        if (lit > 0.01f) {
            Theme.box(g, x, y, w, h, Theme.fade(highlight(), (0.25f + 0.65f * lit) * glowFill.i() / 90f));
            Theme.boxPart(g, x, y, w, h, Theme.fade(0x30FFFFFF, lit), x, y, x + w, y + h / 2);
        }
        if (!label.isEmpty()) {
            int col = Theme.mix(keyText.argb(), pressedText.argb(), lit * 0.85f);
            // centred on the letter's ink: its width already counts the shadow, and 8 px is the letter plus shadow
            ink(g, f, label, x + Math.round((w - Theme.width(f, label)) / 2f), y + (h - 8) / 2, col, lit);
        }
    }

    /** Without the shadow on a held key: dark on the light fill, it would only smudge the letter. */
    private void ink(Gfx g, Font f, String s, int x, int y, int col, float lit) {
        if (lit > 0.5f) g.text(f, vantage.ui.MenuEdits.t(s), x, y, col, false);
        else text(g, f, s, x, y, col);
    }

    private void mouseKey(Gfx g, Font f, int x, int y, int w, String label, int cps, float lit) {
        key(g, f, x, y, w, K, "", lit);
        int col = Theme.mix(keyText.argb(), pressedText.argb(), lit * 0.85f);
        String s = cps + " CPS";
        if (!mouseCps.on()) {
            label = vantage.ui.MenuEdits.t(label);
            ink(g, f, label, x + Math.round((w - Theme.width(f, label)) / 2f), y + (K - 8) / 2, col, lit);
            return;
        }
        g.push();
        // the two lines are 7 + 4 + 7 scaled pixels of ink: centre them in the key. Widths count a trailing pixel
        // with no ink (no shadow here), so centre on width - 1 to keep the text in the middle of the key.
        g.translate(x + w / 2f, y + (K - 18 * 0.75f) / 2f);
        g.scale(0.75f, 0.75f);
        label = vantage.ui.MenuEdits.t(label);
        g.text(f, label, Math.round(-(Theme.width(f, label) - 1) / 2f), 0, col, false);
        g.text(f, s, Math.round(-(Theme.width(f, s) - 1) / 2f), 11, Theme.fade(col, 0.8f), false);
        g.pop();
    }
}
