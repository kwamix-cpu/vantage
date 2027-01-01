package vantage.ui;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.EventLoopGroupHolder;
import net.minecraft.util.Util;
import vantage.Vantage;
import vantage.compat.Gfx;
import vantage.config.Prefs;
import vantage.config.Settings;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The servers you starred in the server list (2.0.2), up to three. The main menu shows them under Options with their icon, who's on
 * and your ping. A favorite is an address of your server list: take the server off that list and it's no favorite either.
 */
public final class Favorites {
    public static final int MAX = 3;

    private Favorites() {}

    // ------------------------------------------------------------------ which ones

    private static List<String> saved() {
        List<String> all = new ArrayList<>();
        for (String s : Prefs.Appearance.FAVORITES.get().split("\\|")) if (!s.isBlank()) all.add(s);
        return all;
    }

    private static void save(List<String> all) {
        Prefs.Appearance.FAVORITES.set(String.join("|", all));
        Settings.save();
    }

    public static boolean has(String address) { return saved().contains(address); }

    private static boolean full(ServerList list) {
        int n = 0;
        for (String s : saved()) if (list.get(s) != null) n++;
        return n >= MAX;
    }

    private static void flip(String address, ServerList list) {
        List<String> all = saved();
        if (!all.remove(address)) {
            if (full(list)) return;
            all.removeIf(s -> list.get(s) == null);   // servers you've deleted since don't take a place
            all.add(address);
        }
        save(all);
    }

    /** A server of the list got another address: it stays your favorite. */
    public static void moved(String from, String to) {
        List<String> all = saved();
        int i = all.indexOf(from);
        if (i < 0 || from.equals(to)) return;
        if (all.contains(to)) all.remove(i);
        else all.set(i, to);
        save(all);
    }

    // ------------------------------------------------------------------ the star in the server list

    /** The star stands right behind the server's name; x and y are the row's content corner. */
    private static int starX(ServerData s, int x) { return x + 35 + Minecraft.getInstance().font.width(s.name) + 5; }

    private static boolean overStar(ServerData s, int x, int y, double mx, double my) {
        int sx = starX(s, x);
        return mx >= sx - 3 && mx < sx + 11 && my >= y - 1 && my < y + 11;
    }

    public static void star(Gfx g, ServerData s, ServerList list, int x, int y, int mx, int my) {
        boolean on = has(s.ip), hot = overStar(s, x, y, mx, my);
        Theme.icon(g, Theme.Icon.STAR, starX(s, x), y + 1, on ? Theme.WARN : hot ? Theme.TEXT : 0x70FFFFFF);
        if (hot) g.raw.setTooltipForNextFrame(Component.literal(on ? "Remove from favorites" : full(list) ? "You already have " + MAX + " favorites. Remove one first"
                : "Add to favorites, to show it on the main menu"), mx, my);
    }

    /** A click on a row of the server list. True when it was on the star. */
    public static boolean click(ServerData s, ServerList list, int x, int y, double mx, double my) {
        if (!overStar(s, x, y, mx, my)) return false;
        Widget.clickSound();
        flip(s.ip, list);
        return true;
    }

    // ------------------------------------------------------------------ on the main menu

    /** Your favorites while the main menu is open: it asks each one once who's on. */
    static final class Shown {
        final List<Server> servers = new ArrayList<>();
        private final ServerStatusPinger pinger = new ServerStatusPinger();
        private volatile boolean closed;

        Shown() {
            List<String> saved = saved();
            if (saved.isEmpty()) return;
            try {
                ServerList list = new ServerList(Minecraft.getInstance());
                list.load();
                for (String ip : saved) {
                    ServerData s = list.get(ip);
                    if (s != null && servers.size() < MAX) servers.add(new Server(s));
                }
            } catch (RuntimeException e) {
                Vantage.LOG.debug("The server list couldn't be read", e);
            }
            for (Server s : servers) Util.ioPool().execute(() -> ask(s));
        }

        private void ask(Server s) {
            try {
                if (!closed) pinger.pingServer(s.data, () -> {}, () -> s.answered = true, EventLoopGroupHolder.remote(Minecraft.getInstance().options.useNativeTransport()));
            } catch (Exception e) {
                s.failed = true;
            }
        }

        void tick() { pinger.tick(); }

        void close() {
            closed = true;
            pinger.removeAll();
            for (Server s : servers) s.icon.close();
        }
    }

    static final class Server {
        final ServerData data;
        private final FaviconTexture icon;
        private byte[] drawn;
        volatile boolean answered, failed;

        Server(ServerData data) {
            this.data = data;
            data.status = null;   // the pinger empties it when nobody answers
            icon = FaviconTexture.forServer(Minecraft.getInstance().getTextureManager(), data.ip);
        }

        private void icon(Gfx g, int x, int y, int size) {
            byte[] now = data.getIconBytes();
            if (now != drawn) {
                drawn = now;
                try {
                    if (now == null) icon.clear();
                    else icon.upload(NativeImage.read(now));
                } catch (Exception | LinkageError e) {
                    icon.clear();
                }
            }
            g.blit(icon.textureLocation(), x, y, size, size, 0, 0, 64, 64, 64, 64, 0xFFFFFFFF);
        }

        /** Who's on, short: 87, 4.2k, 31k. Empty while it's still asking. */
        private String online() {
            var p = data.players;
            if (p == null) return "";
            int n = p.online();
            return n < 1000 ? "" + n : n < 10_000 ? String.format(Locale.ROOT, "%.1fk", Math.floor(n / 100.0) / 10) : n / 1000 + "k";
        }

        private boolean down() { return failed || !answered && data.status == CommonComponents.EMPTY; }

        /** Icon and name; at the right who's on, with a dot in the colour of your ping. narrow: icon and name only. */
        void draw(Gfx g, Font f, int x, int y, int w, int h, boolean over, boolean narrow, int color, int quiet) {
            int size = Math.min(h - 4, 20), in = (h - size) / 2, ty = y + (h - 8) / 2, right = x + w - 7;
            icon(g, x + in + 1, y + in, size);
            int tx = x + in + size + 6;
            if (narrow && over) {   // the name is cut short here
                var tip = Component.literal(data.name + (down() ? ", offline" : answered && data.players != null ? ", " + online() + " on" : ""));
                g.raw.setTooltipForNextFrame(tip, x, y);
            }
            if (!narrow) {
                boolean down = down();
                String say = down ? "Offline" : !answered ? "" : over ? data.ping + " ms" : data.players == null ? "Online" : online() + " on";
                int dot = down ? Theme.BAD : !answered ? Theme.DIM : data.ping < 80 ? Theme.GOOD : data.ping < 180 ? Theme.WARN : Theme.BAD;
                Theme.pill(g, right - 4, ty + 2, 4, 4, dot);
                right -= 8;
                if (!say.isEmpty()) {
                    Theme.right(g, f, say, right, ty, quiet);
                    right -= Theme.width(f, say) + 6;
                }
            }
            Theme.text(g, f, Theme.fit(f, data.name, right - tx), tx, ty, color);
        }
    }
}
