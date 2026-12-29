package vantage.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;
import vantage.Vantage;
import vantage.compat.Gfx;
import vantage.compat.Mc;
import vantage.compat.VScreen;
import vantage.config.Prefs;

import java.util.ArrayList;
import java.util.List;

/**
 * Vantage and Aurora's main menu (2.0.0): the logo, name and buttons on the left over one of Aurora's backgrounds, and you on the
 * right in what you're wearing. It replaces the title screen while Appearance > Custom main menu is on; Vanilla menu in the
 * corner opens Minecraft's own title screen once.
 */
public final class TitleMenuScreen extends VScreen {
    /** True while the Vanilla menu button opens Minecraft's title screen, so it isn't swapped back. */
    public static boolean openingVanilla;

    /** Whether a title screen that is about to open should become this one instead. */
    public static boolean replaces(Object screen) {
        return screen instanceof TitleScreen && !openingVanilla && Prefs.Appearance.TITLE_MENU.on();
    }

    private static final class Button {
        final String label;
        final Theme.Icon icon;
        final boolean primary;
        final Runnable action;
        final int x, y, w, h;
        float hover;

        Button(String label, Theme.Icon icon, boolean primary, Runnable action, int x, int y, int w, int h) {
            this.label = label;
            this.icon = icon;
            this.primary = primary;
            this.action = action;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        boolean over(double mx, double my) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    }

    private final List<Button> buttons = new ArrayList<>();
    private Button scene, account;
    private boolean picking;
    private long openedAt;
    /** How far you've been turned, and the drag that is turning you. */
    private static float turn = 208;
    private double grabbed = Double.NaN;
    private float turnFrom;
    private boolean noPlayer;

    public TitleMenuScreen() { super(Component.literal(Brand.NAME)); }

    private int left() { return Math.max(24, Math.round(width * 0.07f)); }

    /** At a big GUI scale everything is a size smaller, so it all fits. */
    private boolean small() { return height < 290; }

    private int top() { return Math.max(12, (height - (small() ? 176 : 232)) / 2 - (small() ? 12 : 6)); }

    private int playerH() { return Math.min(330, height - 60); }

    @Override
    protected void init() {
        if (openedAt == 0) openedAt = System.currentTimeMillis();
        buttons.clear();
        Font f = Minecraft.getInstance().font;
        int bw = Math.min(190, width / 2 - left()), bh = small() ? 22 : 27, gap = small() ? 4 : 5, x = left(), y = top() + (small() ? 72 : 104);
        buttons.add(new Button("Singleplayer", Theme.Icon.HOME, true, () -> Mc.setScreen(new SelectWorldScreen(this)), x, y, bw, bh));
        y += bh + gap;
        buttons.add(new Button("Multiplayer", Theme.Icon.PEOPLE, false, () -> Mc.setScreen(new JoinMultiplayerScreen(this)), x, y, bw, bh));
        y += bh + gap;
        buttons.add(new Button("Mods and cosmetics", Theme.Icon.HUD, false, () -> Mc.setScreen(new MenuScreen(this)), x, y, bw, bh));
        y += bh + gap;
        buttons.add(new Button("Options", Theme.Icon.GEAR, false, () -> Mc.setScreen(Mc.optionsScreen(this)), x, y, bw, bh));
        // along the top on the right: the background, then quit
        buttons.add(new Button("", Theme.Icon.POWER, false, () -> Minecraft.getInstance().stop(), width - 14 - 22, 14, 22, 22));
        int sw = 0;
        for (String n : Scenes.NAMES) sw = Math.max(sw, Theme.width(f, n));
        sw += 34;
        scene = new Button("", null, false, () -> picking = !picking, width - 14 - 22 - 6 - sw, 14, sw, 22);
        int vw = Theme.width(f, "Vanilla menu") + 14;
        buttons.add(new Button("Vanilla menu", null, false, () -> {
            openingVanilla = true;
            try {
                Mc.setScreen(new TitleScreen());
            } finally {
                openingVanilla = false;
            }
        }, width - 14 - vw, height - 32, vw, 20));
        int aw = Math.min(150, Theme.width(f, You.name()) + 44);
        account = new Button("", null, false, () -> You.switchAccount(this), playerX() - aw / 2, height - 44, aw, 24);
    }

    /** The middle of where you stand. */
    private int playerX() { return Math.round(width * 0.67f); }

    private boolean roomForYou() { return width - left() - 200 > 150; }

    @Override
    protected void drawBackground(Gfx g, int mx, int my, float delta) {
        SceneLoader.update();
        float there = SceneLoader.there();
        if (there > 0) drawPanorama(g, delta);
        if (there < 1) g.fill(0, 0, width, height, Theme.alpha(0x0A111C, Math.round(255 * (1 - there))));
    }

    @Override
    protected void draw(Gfx g, int mx, int my, float delta) {
        Font font = Minecraft.getInstance().font;
        boolean moves = Prefs.Appearance.ANIMATIONS.on();
        float t = moves ? Math.min(1f, (System.currentTimeMillis() - openedAt) / 350f) : 1f;
        t = 1f - (1f - t) * (1f - t) * (1f - t); // ease out
        int left = left(), top = top() - Math.round((1f - t) * 14f);

        // dark behind the words, clearing toward the middle, and a little at the bottom
        int far = Math.round(width * 0.62f), step = Math.max(2, far / 64);
        for (int x = 0; x < far; x += step) {
            float k = 1 - x / (float) far;
            g.fill(x, 0, Math.min(far, x + step), height, Theme.alpha(0x0A111C, Math.round(215 * k * (0.55f + 0.45f * k))));
        }
        g.fillGradient(0, height - 90, width, height, 0x000A111C, 0xB00A111C);

        Logo.draw(g, left, top, small() ? 38 : 58, t);
        String name = Brand.NAME;
        boolean smooth = Face.smooth();
        float size = smooth ? 3f : 2f;
        size = Math.min(small() ? size * 0.8f : size, (roomForYou() ? playerX() - playerH() * 0.3f - left : width - left - 20f) / Math.max(1, Theme.width(font, name)));
        g.push();
        g.translate(left, top + (small() ? 45 : 70));
        g.scale(size, size);
        Theme.textFlat(g, font, name, 0, 0, Theme.alpha(Theme.TEXT, Math.max(5, Math.round(255 * t))));
        g.pop();

        for (Button b : buttons) draw(g, font, b, mx, my, moves);
        you(g, font, mx, my, moves);
        draw(g, font, scene, mx, my, moves);
        Theme.icon(g, Theme.Icon.SUN, scene.x + 8, scene.y + 7, Theme.LABEL);
        Theme.text(g, font, Prefs.Appearance.SCENE.text(), scene.x + 20, scene.y + 7, Theme.TEXT);
        Theme.icon(g, picking ? Theme.Icon.UP : Theme.Icon.DOWN, scene.x + scene.w - 13, scene.y + 7, Theme.LABEL);
        if (picking) {
            Theme.glass(g, scene.x, listY(), scene.w, listH(), 0);
            Theme.frame(g, scene.x, listY(), scene.w, listH(), 0xF20E1724, Theme.BORDER);
            int at = sceneAt(mx, my);
            for (int i = 0; i < Scenes.NAMES.length; i++) {
                int y = listY() + 4 + i * ROW;
                boolean on = Prefs.Appearance.SCENE.i() == i;
                if (on || at == i) Theme.box(g, scene.x + 4, y, scene.w - 8, ROW - 1, on ? Theme.alpha(Theme.accent(), 0x30) : 0x14FFFFFF);
                Theme.text(g, font, Scenes.NAMES[i], scene.x + 11, y + 4, on || at == i ? Theme.TEXT : Theme.LABEL);
            }
        }

        Theme.text(g, font, "Minecraft " + Mc.minecraftVersion() + "   " + Brand.NAME + " " + Vantage.VERSION.split("\\+")[0], left, height - 22, Theme.LABEL);
    }

    private static final int ROW = 17;

    private int listY() { return scene.y + scene.h + 4; }

    private int listH() { return Scenes.NAMES.length * ROW + 7; }

    private int sceneAt(double mx, double my) {
        if (!Theme.inside(mx, my, scene.x, listY() + 4, scene.w, Scenes.NAMES.length * ROW)) return -1;
        return (int) (my - listY() - 4) / ROW;
    }

    /** You, in your skin, cape and wings, with your name under you: drag to turn, click the name for another account. */
    private void you(Gfx g, Font font, int mx, int my, boolean moves) {
        if (roomForYou() && !noPlayer && !picking) {
            int h = playerH(), w = Math.round(h * 0.9f), x = playerX() - w / 2, y = height - 50 - h;
            try {
                var cape = vantage.ui.pages.LockerPage.wearing(false);
                var wings = vantage.ui.pages.LockerPage.wearing(true);
                var skin = You.skin();
                float sway = moves ? 5f * (float) Math.sin(System.currentTimeMillis() % 9000 / 9000.0 * Math.PI * 2) : 0;
                g.player(cape == null ? skin : vantage.badge.Capes.tryOn(skin, cape), turn + sway, false, wings == null ? null : vantage.badge.Wings.of(wings), x, y, w, h);
            } catch (RuntimeException | LinkageError e) {
                Vantage.LOG.warn("Couldn't draw you on the main menu", e);
                noPlayer = true;
            }
        }
        draw(g, font, account, mx, my, moves);
        You.face(g, font, account.x + 6, account.y + 5, 14);
        Theme.text(g, font, Theme.fit(font, You.name(), account.w - 44), account.x + 26, account.y + 8, Theme.TEXT);
        Theme.icon(g, Theme.Icon.DOWN, account.x + account.w - 14, account.y + 8, Theme.LABEL);
    }

    private static void draw(Gfx g, Font font, Button b, int mx, int my, boolean moves) {
        float target = b.over(mx, my) ? 1f : 0f;
        b.hover += (target - b.hover) * (moves ? 0.25f : 1f);
        int color = Theme.TEXT;
        if (b.primary) {
            Theme.box(g, b.x, b.y, b.w, b.h, Theme.mix(Theme.accent(), 0xFFFFFFFF, 0.25f * b.hover));
            color = Theme.onAccent();
        } else Theme.frame(g, b.x, b.y, b.w, b.h, Theme.mix(0xD01A2535, 0xF02A3A50, b.hover), Theme.mix(Theme.BORDER, Theme.alpha(Theme.accent(), 0xA0), b.hover));
        int ty = b.y + (b.h - 8) / 2;
        if (b.label.isEmpty()) {
            if (b.icon != null) Theme.icon(g, b.icon, b.x + (b.w - 8) / 2, ty, color);
        } else if (b.icon != null) {
            Theme.icon(g, b.icon, b.x + 12, ty, color);
            Theme.textFlat(g, font, b.label, b.x + 30, ty, color);
        } else Theme.centered(g, font, b.label, b.x + b.w / 2, ty, Theme.mix(Theme.LABEL, Theme.TEXT, b.hover));
    }

    @Override
    protected boolean onClick(double mx, double my, int button, boolean doubled) {
        if (button != 0) return false;
        if (picking) {
            int i = sceneAt(mx, my);
            if (i >= 0) {
                Widget.clickSound();
                Prefs.Appearance.SCENE.set(i);
                vantage.config.Settings.save();
            }
            if (!scene.over(mx, my)) { picking = false; return true; }
        }
        List<Button> all = new ArrayList<>(buttons);
        all.add(scene);
        all.add(account);
        for (Button b : all) if (b.over(mx, my)) { Widget.clickSound(); b.action.run(); return true; }
        if (roomForYou() && Math.abs(mx - playerX()) < 90 && my > 60) { grabbed = mx; turnFrom = turn; return true; }
        return false;
    }

    @Override
    protected boolean onDrag(double mx, double my, int button, double dx, double dy) {
        if (Double.isNaN(grabbed)) return false;
        turn = turnFrom + (float) (mx - grabbed);
        return true;
    }

    @Override
    protected boolean onRelease(double mx, double my, int button) {
        grabbed = Double.NaN;
        return false;
    }

    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override public boolean isPauseScreen() { return false; }
}
