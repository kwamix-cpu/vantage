package vantage.hud;

import net.minecraft.client.Minecraft;
import vantage.ui.Theme;

/** The server you're on. Idea from EvergreenHUD; written for Vantage. */
public final class ServerHud extends InfoLine {
    final vantage.config.BoolOption useName = own(new vantage.config.BoolOption("hud.server.name", "Server name", "Show the name from your server list instead of the address", false));
    final vantage.config.BoolOption hidePort = own(new vantage.config.BoolOption("hud.server.port", "Hide port", "Leave off the :25565 at the end", true));
    final vantage.config.BoolOption players = own(new vantage.config.BoolOption("hud.server.players", "Player count", "Also show how many players are in the tab list", false));

    ServerHud() { super("server", "Server", "The address of the server you're playing on", 8, -24); }

    @Override public Theme.Icon icon() { return Theme.Icon.PEOPLE; }

    @Override String label() { return "Server"; }

    @Override String template() { return "play.example.net" + (players.on() ? " · 000" : ""); }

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
        return v + count;
    }
}
