package vantix.system;

import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.status.ServerStatus;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** The last answer of each server in the list, to show while a new one is on its way. */
public final class ServerAnswers {
    private ServerAnswers() {}

    private record Answer(Component motd, Component status, Component version, int protocol, ServerStatus.Players players, List<Component> names) {}

    private static final Map<String, Answer> ANSWERS = new ConcurrentHashMap<>();

    public static void keep(ServerData s) {
        if (s.motd == null || s.status == null) return;
        ANSWERS.put(s.ip, new Answer(s.motd, s.status, s.version, s.protocol, s.players, s.playerList));
    }

    public static void show(ServerData s) {
        Answer a = ANSWERS.get(s.ip);
        if (a == null) return;
        s.motd = a.motd;
        s.status = a.status;
        s.version = a.version;
        s.protocol = a.protocol;
        s.players = a.players;
        s.playerList = a.names;
    }
}
