package vantage.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.PlayerSkin;
import vantage.coach.CoachMode;
import vantage.compat.Gfx;

/** You, as the main menu and the mod menu show you: your name, your skin's face and your tier badge. */
public final class You {
    private You() {}

    /** The skin of each account shown, by its id: yours and the ones in the account switcher. */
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

    /** Your face, size x size. Falls back to a letter badge if the skin can't be drawn. */
    public static void face(Gfx g, net.minecraft.client.gui.Font font, int x, int y, int size) {
        try {
            Minecraft mc = Minecraft.getInstance();
            g.face(SKINS.computeIfAbsent(mc.getUser().getProfileId(), k -> mc.getSkinManager().createLookup(mc.getGameProfile(), false)).get(), x, y, size);
            return;
        } catch (Throwable ignored) {
            // no skin system yet (very early) or a changed API: the letter badge below
        }
        letter(g, font, name(), x, y, size);
    }

    /** The face of one of your other accounts. Their skin is asked for once, in the background; a default one shows until then. */
    public static void face(Gfx g, net.minecraft.client.gui.Font font, java.util.UUID id, String name, int x, int y, int size) {
        Minecraft mc = Minecraft.getInstance();
        if (id.equals(mc.getUser().getProfileId())) { face(g, font, x, y, size); return; }
        try {
            var skin = SKINS.get(id);
            if (skin == null) {
                SKINS.put(id, skin = mc.getSkinManager().createLookup(new com.mojang.authlib.GameProfile(id, name), false));
                Thread t = new Thread(() -> {
                    var found = mc.services().sessionService().fetchProfile(id, false);
                    if (found != null) mc.execute(() -> SKINS.put(id, mc.getSkinManager().createLookup(found.profile(), false)));
                }, "Vantage account skin");
                t.setDaemon(true);
                t.start();
            }
            g.face(skin.get(), x, y, size);
        } catch (Throwable e) {
            letter(g, font, name, x, y, size);
        }
    }

    private static void letter(Gfx g, net.minecraft.client.gui.Font font, String name, int x, int y, int size) {
        Theme.gradientBox(g, x, y, size, size, Theme.accent(), Theme.accent2());
        Theme.centered(g, font, name.substring(0, 1).toUpperCase(), x + size / 2, y + (size - 8) / 2, 0xFFFFFFFF);
    }

}
