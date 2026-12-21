package vantage.account;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;

/** The whole Microsoft to Minecraft sign-in against a stand-in server. */
class MicrosoftLoginTest {
    private static final String ID = "069a79f444e94726a5befca90e38aaf5";

    private HttpServer server;
    /** What each path was sent, and what it answers when a test changes it: "status body". */
    private final Map<String, String> got = new ConcurrentHashMap<>(), answers = new ConcurrentHashMap<>();

    @BeforeEach
    void start() throws Exception {
        answers.put("/token", "200 {\"access_token\":\"ms\",\"refresh_token\":\"r2\"}");
        answers.put("/xbox", "200 {\"Token\":\"xbl\"}");
        answers.put("/xsts", "200 {\"Token\":\"xsts\",\"DisplayClaims\":{\"xui\":[{\"uhs\":\"hash\"}]}}");
        answers.put("/mc", "200 {\"access_token\":\"game\",\"expires_in\":86400}");
        answers.put("/profile", "200 {\"id\":\"" + ID + "\",\"name\":\"Notch\"}");
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(Executors.newCachedThreadPool(r -> { Thread t = new Thread(r); t.setDaemon(true); return t; }));
        server.createContext("/", x -> {
            String path = x.getRequestURI().getPath();
            String auth = x.getRequestHeaders().getFirst("Authorization");
            got.put(path, auth != null ? auth : new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String a = answers.get(path);
            byte[] body = a.substring(4).getBytes(StandardCharsets.UTF_8);
            x.sendResponseHeaders(Integer.parseInt(a.substring(0, 3)), body.length);
            x.getResponseBody().write(body);
            x.close();
        });
        server.start();
    }

    @AfterEach
    void stop() { server.stop(0); }

    private MicrosoftLogin login() {
        String b = "http://127.0.0.1:" + server.getAddress().getPort();
        return new MicrosoftLogin(new MicrosoftLogin.Endpoints(b + "/authorize", b + "/token", b + "/xbox", b + "/xsts", b + "/mc", b + "/profile"), "app");
    }

    private static Map<String, String> fields(String q) {
        Map<String, String> m = new HashMap<>();
        for (String p : q.split("&")) m.put(p.split("=", 2)[0], URLDecoder.decode(p.split("=", 2)[1], StandardCharsets.UTF_8));
        return m;
    }

    private static int visit(String url) {
        try {
            HttpURLConnection c = (HttpURLConnection) URI.create(url.replace("localhost", "127.0.0.1")).toURL().openConnection(java.net.Proxy.NO_PROXY);
            return c.getResponseCode();
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void browserSignIn() throws Exception {
        Map<String, String> asked = new HashMap<>();
        MicrosoftLogin.Session s = login().withBrowser(url -> {
            asked.putAll(fields(URI.create(url).getRawQuery()));
            String back = asked.get("redirect_uri");
            try {
                new Socket("127.0.0.1", URI.create(back).getPort()); // a spare browser connection that stays silent
            } catch (Exception e) {
                throw new AssertionError(e);
            }
            assertEquals(404, visit(back + "/favicon.ico"));
            assertEquals(404, visit(back + "/?code=evil&state=guess"));
            assertEquals(200, visit(back + "/?code=good%2Fcode&state=" + asked.get("state")));
        });
        assertEquals(MicrosoftLogin.uuid(ID), s.id());
        assertEquals("Notch", s.name());
        assertEquals("game", s.accessToken());
        assertEquals("r2", s.refreshToken());
        assertTrue(s.expires() > System.currentTimeMillis() + 80_000_000L);

        Map<String, String> sent = fields(got.get("/token"));
        assertEquals("good/code", sent.get("code"));
        assertEquals(asked.get("redirect_uri"), sent.get("redirect_uri"));
        assertEquals(asked.get("code_challenge"), Base64.getUrlEncoder().withoutPadding().encodeToString(
                MessageDigest.getInstance("SHA-256").digest(sent.get("code_verifier").getBytes(StandardCharsets.US_ASCII))));
        JsonObject mc = JsonParser.parseString(got.get("/mc")).getAsJsonObject();
        assertEquals("XBL3.0 x=hash;xsts", mc.get("identityToken").getAsString());
        assertEquals("Bearer game", got.get("/profile"));
    }

    @Test
    void refreshKeepsTheOldTokenWhenNoNewOneComes() throws Exception {
        answers.put("/token", "200 {\"access_token\":\"ms\"}");
        assertEquals("r1", login().withRefreshToken("r1").refreshToken());
        assertEquals("r1", fields(got.get("/token")).get("refresh_token"));
    }

    @Test
    void cancelling() {
        MicrosoftLogin l = login();
        assertThrows(MicrosoftLogin.CancelledException.class, () -> l.withBrowser(url -> l.cancel()));
        assertThrows(MicrosoftLogin.CancelledException.class, () -> login().withBrowser(url -> {
            Map<String, String> q = fields(URI.create(url).getRawQuery());
            visit(q.get("redirect_uri") + "/?error=access_denied&state=" + q.get("state"));
        }));
    }

    @Test
    void failuresSayWhatToDo() {
        answers.put("/token", "400 {\"error\":\"invalid_grant\"}");
        assertThrows(MicrosoftLogin.SignInAgainException.class, () -> login().withRefreshToken("r1"));
        answers.put("/token", "200 {\"access_token\":\"ms\",\"refresh_token\":\"r2\"}");
        answers.put("/profile", "404 {}");
        assertTrue(message().contains("own Minecraft"));
        answers.put("/mc", "403 {}");
        assertTrue(message().contains("approved"));
        answers.put("/xsts", "401 {\"XErr\":2148916233}");
        assertTrue(message().contains("Xbox profile"));
        answers.put("/xbox", "502 <html>secret</html>");
        assertFalse(message().contains("secret"));
    }

    private String message() {
        return assertThrows(MicrosoftLogin.LoginException.class, () -> login().withRefreshToken("r1")).getMessage();
    }
}
