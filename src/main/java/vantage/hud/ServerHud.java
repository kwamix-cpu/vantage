package vantage.hud;

import net.minecraft.client.Minecraft;
import vantage.ui.Theme;

/** The server you're on. Idea from EvergreenHUD; written for Vantage. */
public final class ServerHud extends InfoLine {
    final vantage.config.BoolOption useName = own(new vantage.config.BoolOption("hud.server.name", "Server name", "Show the name from your server list instead of the address", false));
    final vantage.config.BoolOption hidePort = own(new vantage.config.BoolOption("hud.server.port", "Hide port", "Leave off the :25565 at the end", true));
    final vantage.config.BoolOption players = own(new vantage.config.BoolOption("hud.server.players", "Player count", "Also show how many players are in the tab list", false));

    // 1.3.14
    final vantage.config.BoolOption domain = own(new vantage.config.BoolOption("hud.server.domain", "Short address", "Leave off play., mc. and the like in front", false));
    final vantage.config.BoolOption hideIp = own(new vantage.config.BoolOption("hud.server.hideIp", "Hide the address", "Write \"Hidden\" instead, for streaming", false));
    final vantage.config.BoolOption solo = own(new vantage.config.BoolOption("hud.server.solo", "Show in singleplayer", "Show \"Singleplayer\" in your own worlds", true));

    ServerHud() { super("server", "Server", "The address of the server you're playing on", 1, 0, 8); stackedAt(8, -6, -24); }

    @Override public Theme.Icon icon() { return Theme.Icon.PEOPLE; }

    @Override String label() { return "Server"; }

    /** Only the player count changes: an address keeps its own digits. */
    @Override String room(String v) {
        int i = players.on() ? v.lastIndexOf(" · ") : -1;
        return i < 0 ? v : v.substring(0, i) + Steady.room(v.substring(i), 3);
    }

    @Override String value(boolean p) {
        if (p) return "play.example.net" + (players.on() ? " · 128" : "");
        Minecraft mc = Minecraft.getInstance();
        String count = "";
        try {
            if (players.on() && mc.getConnection() != null) count = " · " + mc.getConnection().getOnlinePlayers().size();
        } catch (Throwable ignored) {
        }
        if (mc.hasSingleplayerServer()) return "Singleplayer" + count;
        var s = mc.getCurrentServer();
        if (s == null) return "-";
        String v = useName.on() && s.name != null && !s.name.isBlank() ? s.name : s.ip;
        if (hidePort.on() && !useName.on() && v.matches(".*:\\d+$")) v = v.substring(0, v.lastIndexOf(':'));
        if (hideIp.on()) v = "Hidden";
        else if (domain.on() && !useName.on()) v = shortAddress(v);
        return v + count;
    }

    @Override public boolean active() { return solo.on() || !Minecraft.getInstance().hasSingleplayerServer(); }

    /** "play.example.net" as "example.net"; numeric addresses stay whole. */
    static String shortAddress(String v) {
        String[] p = v.split("\\.");
        return p.length < 3 || v.matches("[0-9.:]+") ? v : v.substring(p[0].length() + 1);
    }
}
