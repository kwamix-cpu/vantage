package vantage.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.PlayerSkin;
import vantage.coach.CoachMode;
import vantage.compat.Gfx;

/** You, as the main menu and the mod menu show you: your name, your skin's face and your tier badge. */
public final class You {
    private You() {}

    /** The skin of each account you've played as, by its id. */
    private static final java.util.Map<java.util.UUID, java.util.function.Supplier<PlayerSkin>> SKINS = new java.util.concurrent.ConcurrentHashMap<>();

    public static String name() {
        Minecraft mc = Minecraft.getInstance();
        try {
            if (mc.player != null) return mc.player.getName().getString();
            String n = mc.getUser().getName();
            return n == null || n.isEmpty() ? "Player" : n;
        } catch (Throwable t) {
            return "Player";
        }
    }

    /** Your skin; one of the game's own until yours is loaded. */
    public static PlayerSkin skin() {
        Minecraft mc = Minecraft.getInstance();
        return SKINS.computeIfAbsent(mc.getUser().getProfileId(), k -> mc.getSkinManager().createLookup(mc.getGameProfile(), false)).get();
    }

    /** Your face, size x size. Falls back to a letter badge if the skin can't be drawn. */
    public static void face(Gfx g, net.minecraft.client.gui.Font font, int x, int y, int size) {
        try {
            g.face(skin(), x, y, size);
            return;
        } catch (Throwable ignored) {
            // no skin system yet (very early) or a changed API: the letter badge below
        }
        letter(g, font, name(), x, y, size);
    }

    /** Opens the account switcher (the In-Game Account Switcher mod inside Vantage's jar); closing it goes back to {@code parent}. */
    public static void switchAccount(net.minecraft.client.gui.screens.Screen parent) {
        try {
            vantage.compat.Mc.setScreen(new ru.vidtu.ias.screen.AccountScreen(parent));
        } catch (LinkageError e) {
            vantage.Vantage.LOG.warn("In-Game Account Switcher isn't loaded", e); // someone took it out, or put in one that has changed
        }
    }

    /** Any player's face: yours, that of someone on this server, or else the first letter of their name on a colour of their own. */
    public static void face(Gfx g, net.minecraft.client.gui.Font font, String name, int x, int y, int size) {
        if (name.equalsIgnoreCase(name())) { face(g, font, x, y, size); return; }
        try {
            var net = Minecraft.getInstance().getConnection();
            var info = net == null ? null : net.getPlayerInfo(name);
            if (info != null) { g.face(info.getSkin(), x, y, size); return; }
        } catch (RuntimeException e) {
            // the letter instead
        }
        int own = 0xFF000000 | java.awt.Color.HSBtoRGB((name.toLowerCase(java.util.Locale.ROOT).hashCode() & 1023) / 1023f, 0.45f, 0.62f);
        Theme.box(g, x, y, size, size, own);
        Theme.centered(g, font, name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(java.util.Locale.ROOT), x + size / 2, y + (size - 8) / 2, 0xFFFFFFFF);
    }

    private static void letter(Gfx g, net.minecraft.client.gui.Font font, String name, int x, int y, int size) {
        Theme.gradientBox(g, x, y, size, size, Theme.accent(), Theme.accent2());
        Theme.centered(g, font, name.substring(0, 1).toUpperCase(), x + size / 2, y + (size - 8) / 2, 0xFFFFFFFF);
    }

}
