package vantage.account;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

/**
 * Signs in to Minecraft with a Microsoft account. The password is only ever typed on Microsoft's own page in the
 * player's browser; Vantage gets a one-time code back on a local address (OAuth code flow with PKCE), then trades it
 * along Microsoft, Xbox Live and Minecraft. Everything here blocks, so call it from a background thread. Error
 * messages never hold a token or a server's raw answer, so they are safe to show and log.
 */
final class MicrosoftLogin {
    /** Where each step goes. */
    record Endpoints(String authorize, String token, String xbox, String xsts, String minecraft, String profile) {
        static final Endpoints LIVE = new Endpoints(
                "https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize",
                "https://login.microsoftonline.com/consumers/oauth2/v2.0/token",
                "https://user.auth.xboxlive.com/user/authenticate",
                "https://xsts.auth.xboxlive.com/xsts/authorize",
                "https://api.minecraftservices.com/authentication/login_with_xbox",
                "https://api.minecraftservices.com/minecraft/profile");
    }

    /** A signed-in Minecraft account: its access token (until {@code expires}) and the token that renews it. */
    record Session(UUID id, String name, String accessToken, long expires, String refreshToken) {
        @Override public String toString() { return "Session[" + name + "]"; } // never the tokens
    }

    /** Something the player can be told as it is. */
    static class LoginException extends Exception {
        LoginException(String message) { super(message); }
    }

    /** Microsoft no longer accepts the saved sign-in: the player has to sign in again. */
    static final class SignInAgainException extends LoginException {
        SignInAgainException() { super("Microsoft wants you to sign in to this account again."); }
    }

    static final class CancelledException extends LoginException {
        CancelledException() { super("Sign-in cancelled."); }
    }

    private static final String SCOPE = "XboxLive.signin offline_access";
    private static final long BROWSER_WAIT_S = 5 * 60;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Endpoints to;
    private final String appId;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    private final CompletableFuture<String> code = new CompletableFuture<>();

    MicrosoftLogin(Endpoints to, String appId) {
        this.to = to;
        this.appId = appId;
    }

    /** Stops waiting for the browser. */
    void cancel() { code.completeExceptionally(new CancelledException()); }

    // ------------------------------------------------------------------ the two ways in

    /** Signs in with the browser: {@code openPage} gets Microsoft's sign-in address to open. */
    Session withBrowser(Consumer<String> openPage) throws Exception {
        String verifier = random(48), state = random(24);
        String challenge = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        try (ServerSocket server = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))) {
            // Microsoft ignores the port of a localhost redirect, so any free one works
            String redirect = "http://localhost:" + server.getLocalPort();
            Thread t = new Thread(() -> listen(server, state), "Vantage sign-in page");
            t.setDaemon(true);
            t.start();
            openPage.accept(to.authorize() + "?" + form(Map.of("client_id", appId, "response_type", "code", "redirect_uri", redirect,
                    "scope", SCOPE, "state", state, "code_challenge", challenge, "code_challenge_method", "S256", "prompt", "select_account")));
            String c;
            try {
                c = code.get(BROWSER_WAIT_S, TimeUnit.SECONDS);
            } catch (TimeoutException e) {
                throw new LoginException("Nobody signed in within 5 minutes. Try again.");
            } catch (ExecutionException e) {
                throw e.getCause() instanceof LoginException l ? l : new LoginException("The sign-in page failed. Try again.");
            }
            return finish(token(Map.of("client_id", appId, "grant_type", "authorization_code", "code", c,
                    "redirect_uri", redirect, "code_verifier", verifier, "scope", SCOPE)), null);
        }
    }

    /** Signs in again with a saved refresh token, no browser needed. */
    Session withRefreshToken(String refreshToken) throws Exception {
        return finish(token(Map.of("client_id", appId, "grant_type", "refresh_token", "refresh_token", refreshToken, "scope", SCOPE)), refreshToken);
    }

    // ------------------------------------------------------------------ the browser coming back

    private void listen(ServerSocket server, String state) {
        while (!server.isClosed()) {
            try {
                Socket s = server.accept();
                // browsers open spare connections that never send anything, so each gets its own thread
                Thread t = new Thread(() -> answer(s, state), "Vantage sign-in page");
                t.setDaemon(true);
                t.start();
            } catch (IOException e) {
                return; // closed: signed in, cancelled or timed out
            }
        }
    }

    private void answer(Socket socket, String state) {
        try (socket) {
            socket.setSoTimeout(10_000);
            String line = requestLine(socket.getInputStream());
            String[] parts = line.split(" ");
            Map<String, String> q = parts.length >= 2 && parts[0].equals("GET") && parts[1].startsWith("/?") ? query(parts[1].substring(2)) : Map.of();
            // anything without the state this sign-in made up is not Microsoft answering this sign-in
            if (!state.equals(q.get("state"))) {
                page(socket, "404 Not Found", "Nothing here", "This page is only used while you sign in from Vantage.");
            } else if (q.get("code") != null) {
                page(socket, "200 OK", "Signed in", "You can close this tab and go back to Minecraft.");
                code.complete(q.get("code"));
            } else {
                page(socket, "200 OK", "Not signed in", "The sign-in was cancelled. You can close this tab and go back to Minecraft.");
                code.completeExceptionally("access_denied".equals(q.get("error")) ? new CancelledException()
                        : new LoginException("Microsoft didn't allow the sign-in. Try again."));
            }
        } catch (IOException ignored) { // a connection that went away or never spoke
        }
    }

    private static String requestLine(InputStream in) throws IOException {
        StringBuilder b = new StringBuilder();
        for (int c; b.length() < 8192 && (c = in.read()) >= 0 && c != '\r' && c != '\n'; ) b.append((char) c);
        // read the headers too: closing with unread input can reset the connection before the page shows
        for (int c, n = 0, newlines = 0; n < 65536 && newlines < 2 && (c = in.read()) >= 0; n++) {
            if (c == '\n') newlines++;
            else if (c != '\r') newlines = 0;
        }
        return b.toString();
    }

    private static void page(Socket s, String status, String title, String text) throws IOException {
        byte[] body = ("<!doctype html><html lang=en><meta charset=utf-8><title>Vantage</title><style>body{background:#0c1219;color:#e6ecf5;"
                + "font:16px system-ui,sans-serif;display:grid;place-content:center;height:100vh;margin:0;text-align:center}h1{color:#22c3e6}</style><h1>"
                + title + "</h1><p>" + text + "</p></html>").getBytes(StandardCharsets.UTF_8);
        s.getOutputStream().write(("HTTP/1.1 " + status + "\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: " + body.length
                + "\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        s.getOutputStream().write(body);
        s.getOutputStream().flush();
    }

    // ------------------------------------------------------------------ Microsoft, Xbox Live, Minecraft

    private JsonObject token(Map<String, String> fields) throws Exception {
        Answer a = send("Microsoft", HttpRequest.newBuilder(URI.create(to.token())).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form(fields))));
        if (a.status == 200) return a.json;
        String error = text(a.json, "error");
        if ("invalid_grant".equals(error) || "interaction_required".equals(error)) throw new SignInAgainException();
        if ("unauthorized_client".equals(error) || "invalid_client".equals(error)) throw new LoginException("Microsoft doesn't accept Vantage's app right now.");
        throw failed("Microsoft", a.status);
    }

    private Session finish(JsonObject ms, String oldRefresh) throws Exception {
        // Microsoft may hand out a new refresh token each time; the old one stays good when it doesn't
        String refresh = ms.has("refresh_token") ? need(ms, "refresh_token", "Microsoft") : oldRefresh;
        if (refresh == null) throw new LoginException("Microsoft's answer was incomplete. Try again.");

        JsonObject props = new JsonObject();
        props.addProperty("AuthMethod", "RPS");
        props.addProperty("SiteName", "user.auth.xboxlive.com");
        props.addProperty("RpsTicket", "d=" + need(ms, "access_token", "Microsoft"));
        Answer xbox = postJson("Xbox Live", to.xbox(), xboxBody(props, "http://auth.xboxlive.com"));
        if (xbox.status != 200) throw failed("Xbox Live", xbox.status);

        props = new JsonObject();
        props.addProperty("SandboxId", "RETAIL");
        JsonArray tokens = new JsonArray();
        tokens.add(need(xbox.json, "Token", "Xbox Live"));
        props.add("UserTokens", tokens);
        Answer xsts = postJson("Xbox Live", to.xsts(), xboxBody(props, "rp://api.minecraftservices.com/"));
        if (xsts.status == 401) throw new LoginException(xboxProblem(xsts.json));
        if (xsts.status != 200) throw failed("Xbox Live", xsts.status);

        JsonObject body = new JsonObject();
        body.addProperty("identityToken", "XBL3.0 x=" + userHash(xsts.json) + ";" + need(xsts.json, "Token", "Xbox Live"));
        Answer mc = postJson("Minecraft", to.minecraft(), body);
        if (mc.status == 403) throw new LoginException("Mojang hasn't approved Vantage's sign-in yet.");
        if (mc.status != 200) throw failed("Minecraft", mc.status);
        String access = need(mc.json, "access_token", "Minecraft");
        long seconds = mc.json.get("expires_in") instanceof JsonElement e && e.isJsonPrimitive() ? e.getAsLong() : 3600;

        Answer me = send("Minecraft", HttpRequest.newBuilder(URI.create(to.profile())).header("Authorization", "Bearer " + access).GET());
        if (me.status == 404) throw new LoginException("That account doesn't own Minecraft: Java Edition, or has no name yet.");
        if (me.status != 200) throw failed("Minecraft", me.status);
        UUID id;
        try {
            id = uuid(need(me.json, "id", "Minecraft"));
        } catch (IllegalArgumentException e) {
            throw new LoginException("Minecraft's answer was incomplete. Try again.");
        }
        return new Session(id, need(me.json, "name", "Minecraft"), access, System.currentTimeMillis() + seconds * 1000, refresh);
    }

    private static JsonObject xboxBody(JsonObject props, String relyingParty) {
        JsonObject b = new JsonObject();
        b.add("Properties", props);
        b.addProperty("RelyingParty", relyingParty);
        b.addProperty("TokenType", "JWT");
        return b;
    }

    private static String userHash(JsonObject xsts) throws LoginException {
        try {
            return xsts.getAsJsonObject("DisplayClaims").getAsJsonArray("xui").get(0).getAsJsonObject().get("uhs").getAsString();
        } catch (RuntimeException e) {
            throw new LoginException("Xbox Live's answer was incomplete. Try again.");
        }
    }

    private static String xboxProblem(JsonObject j) {
        String err = text(j, "XErr");
        return switch (err == null ? "" : err) {
            case "2148916227" -> "This account is banned from Xbox Live.";
            case "2148916233" -> "This Microsoft account has no Xbox profile. Make one at xbox.com, then try again.";
            case "2148916235" -> "Xbox Live isn't available in this account's country.";
            case "2148916236", "2148916237" -> "This account needs an age check on xbox.com first.";
            case "2148916238" -> "This is a child account: a parent has to add it to a Microsoft family first.";
            default -> "Xbox Live didn't accept this account.";
        };
    }

    // ------------------------------------------------------------------ small helpers

    private record Answer(int status, JsonObject json) {}

    private Answer postJson(String who, String url, JsonObject body) throws Exception {
        return send(who, HttpRequest.newBuilder(URI.create(url)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())));
    }

    private Answer send(String who, HttpRequest.Builder b) throws Exception {
        HttpResponse<String> res;
        try {
            res = http.send(b.timeout(Duration.ofSeconds(30)).header("Accept", "application/json").header("User-Agent", "Vantage").build(),
                    HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new LoginException("Couldn't reach " + who + ". Check your internet and try again.");
        }
        JsonObject o = new JsonObject();
        try {
            if (JsonParser.parseString(res.body()) instanceof JsonObject j) o = j;
        } catch (RuntimeException ignored) { // an error page; the status says enough
        }
        return new Answer(res.statusCode(), o);
    }

    private static LoginException failed(String who, int status) {
        if (status == 429) return new LoginException("Too many sign-ins in a row. Wait a minute and try again.");
        return new LoginException(who + " answered with an error (" + status + "). Try again in a bit.");
    }

    private static String text(JsonObject o, String k) {
        return o.get(k) instanceof JsonElement e && e.isJsonPrimitive() ? e.getAsString() : null;
    }

    private static String need(JsonObject o, String k, String who) throws LoginException {
        String s = text(o, k);
        if (s == null || s.isEmpty()) throw new LoginException(who + "'s answer was incomplete. Try again.");
        return s;
    }

    /** A UUID as Mojang writes it, without dashes. */
    static UUID uuid(String s) {
        if (s.length() != 32) throw new IllegalArgumentException("not a UUID");
        return new UUID(Long.parseUnsignedLong(s.substring(0, 16), 16), Long.parseUnsignedLong(s.substring(16), 16));
    }

    private static String random(int bytes) {
        byte[] b = new byte[bytes];
        RANDOM.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    private static String form(Map<String, String> fields) {
        StringBuilder b = new StringBuilder();
        fields.forEach((k, v) -> b.append(b.isEmpty() ? "" : "&").append(k).append('=')
                .append(URLEncoder.encode(v, StandardCharsets.UTF_8).replace("+", "%20")));
        return b.toString();
    }

    private static Map<String, String> query(String q) {
        Map<String, String> out = new LinkedHashMap<>();
        for (String p : q.split("&")) {
            int eq = p.indexOf('=');
            if (eq <= 0) continue;
            try {
                out.put(p.substring(0, eq), URLDecoder.decode(p.substring(eq + 1), StandardCharsets.UTF_8));
            } catch (IllegalArgumentException ignored) { // a bad escape: not from Microsoft
            }
        }
        return out;
    }
}
