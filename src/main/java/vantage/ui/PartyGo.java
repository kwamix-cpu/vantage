package vantage.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import vantage.compat.Gfx;
import vantage.compat.Hooks;
import vantage.compat.Mc;
import vantage.compat.VScreen;
import vantage.remote.PartyTrip;

/** "KaiPlays joined hypixel.net, going there in 5" with Stay here: over the game, over Overglow's screens, and as a button on Minecraft's own (2.0.1). */
public final class PartyGo {
    private PartyGo() {}

    private static final int W = 236, H = 42, Y = 30;

    private static Button button;
    private static Screen buttonOn;

    private static String when() {
        int s = PartyTrip.seconds();
        return s < 0 ? "Going there after this fight" : "Going there in " + s;
    }

    public static void hud(Gfx g) {
        FriendsPanel.poll(net.minecraft.client.Minecraft.getInstance());
        if (PartyTrip.waiting() && Mc.screen() == null) draw(g, -1, -1);
    }

    /** Over one of Overglow's own screens. */
    public static void over(Gfx g, int mx, int my) { if (PartyTrip.waiting()) draw(g, mx, my); }

    private static int left() { return (Minecraft.getInstance().getWindow().getGuiScaledWidth() - W) / 2; }

    private static void draw(Gfx g, int mx, int my) {
        Font f = Minecraft.getInstance().font;
        int x = left();
        Theme.overlay(g, x, Y, W, H);
        Stage.icon(g, Theme.Icon.PEOPLE, x + 16, Y + 18, 2, Theme.accentSoft());
        String key = PartyTrip.stayKey(), stay = mx < 0 && !key.isEmpty() ? "[" + key + "] Stay here" : "Stay here";
        int bw = Theme.width(f, stay) + 14, bx = x + W - bw - 8;
        Theme.text(g, f, Theme.fit(f, PartyTrip.line(), W - 38), x + 31, Y + 7, Theme.TEXT);
        Theme.text(g, f, Theme.fit(f, when(), bx - x - 36), x + 31, Y + 22, Theme.LABEL);
        boolean hot = stayAt(mx, my);
        Theme.frame(g, bx, Y + 18, bw, 16, hot ? 0xFF34445A : 0xFF2A3A50, hot ? Theme.accent() : Theme.BORDER_HOT);
        Theme.text(g, f, stay, bx + 7, Y + 22, Theme.TEXT);
        g.fill(x, Y + H - 2, x + Math.round(W * PartyTrip.share()), Y + H, Theme.accent());
    }

    private static boolean stayAt(double mx, double my) {
        int bw = Theme.width(Minecraft.getInstance().font, "Stay here") + 14;
        return Theme.inside(mx, my, left() + W - bw - 8, Y + 18, bw, 16);
    }

    /** True when the click was on Stay here. */
    public static boolean click(double mx, double my) {
        if (!PartyTrip.waiting() || !stayAt(mx, my)) return false;
        Widget.clickSound();
        PartyTrip.stay();
        return true;
    }

    /** Every tick: the button on Minecraft's own screens. */
    static void tick() {
        Screen s = Mc.screen();
        if (!PartyTrip.waiting() || s != buttonOn) {
            if (button != null) button.visible = button.active = false;
            button = null;
            buttonOn = null;
        }
        if (!PartyTrip.waiting() || s == null || s instanceof VScreen) return;
        Component text = Component.literal(PartyTrip.line() + ". " + when() + ". Stay here");
        if (button == null || !s.children().contains(button)) {
            int w = Math.min(s.width - 8, Minecraft.getInstance().font.width(text) + 24);
            button = Button.builder(text, b -> PartyTrip.stay()).bounds((s.width - w) / 2, 4, w, 20).build();
            buttonOn = s;
            Hooks.addButton(s, button);
        }
        button.setMessage(text);
    }
}
