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

    /** Another account's skin; one of the game's own until it's loaded, and for names that aren't a Minecraft account. */
    public static PlayerSkin skin(java.util.UUID id, String name) {
        return SKINS.computeIfAbsent(id, k -> {
            Minecraft mc = Minecraft.getInstance();
            var plain = net.minecraft.client.resources.DefaultPlayerSkin.get(id);
            if (id.version() != 4) return () -> plain;
            var found = new java.util.concurrent.atomic.AtomicReference<>(plain);
            java.util.concurrent.CompletableFuture.supplyAsync(() -> {
                var r = mc.services().sessionService().fetchProfile(id, false);
                return r == null ? null : r.profile();
            }).thenCompose(p -> p == null ? java.util.concurrent.CompletableFuture.completedFuture(java.util.Optional.<PlayerSkin>empty()) : mc.getSkinManager().get(p))
                    .thenAccept(s -> s.ifPresent(found::set))
                    .exceptionally(e -> null);   // no internet: the game's own skin stays
            return found::get;
        }).get();
    }

    /** You changed your skin: what the menus show from now on. */
    public static void changed(PlayerSkin skin) { SKINS.put(Minecraft.getInstance().getUser().getProfileId(), () -> skin); }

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
