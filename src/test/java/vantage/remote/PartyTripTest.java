package vantage.remote;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** When the party follows its leader, and why somebody stays. */
class PartyTripTest {
    private static JsonObject j(String s) { return JsonParser.parseString(s).getAsJsonObject(); }

    @Test void sameServerWrittenTwoWays() {
        assertEquals("play.example.net", PartyTrip.plain(" Play.Example.net:25565 "));
        assertEquals("play.example.net:25566", PartyTrip.plain("play.example.net:25566"));
        assertEquals("", PartyTrip.plain(null));
    }

    @Test void nobodyIsSentToAnAddressAtHome() {
        for (String a : new String[]{"localhost", "127.0.0.1:25565", "192.168.1.4", "10.0.0.2", "172.16.4.4", "[::1]", ""}) assertFalse(PartyTrip.reachable(a), a);
        for (String a : new String[]{"play.example.net", "8.8.4.4:25570", "172.32.0.1", "10minigames.net"}) assertTrue(PartyTrip.reachable(a), a);
    }

    @Test void saysWhyYouStay() {
        assertEquals("", PartyTrip.why(j("{\"version\":{\"name\":\"26.2\",\"protocol\":776},\"players\":{\"max\":20,\"online\":3}}"), 776));
        assertEquals("it's full", PartyTrip.why(j("{\"version\":{\"protocol\":776},\"players\":{\"max\":20,\"online\":20}}"), 776));
        assertEquals("it needs another Minecraft version (Paper 1.8.8)", PartyTrip.why(j("{\"version\":{\"name\":\"Paper 1.8.8\",\"protocol\":47}}"), 776));
        assertEquals("it doesn't answer", PartyTrip.why(null, 776));
    }
}
