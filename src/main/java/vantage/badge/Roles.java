package vantage.badge;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import vantage.Vantage;
import vantage.config.Prefs;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * The Vantage logo next to a player's nametag, coloured by their role. Roles are handed out by in-game name in
 * roles.json on the main branch of the Vantage repo, so only whoever controls the repo can give anyone a colour.
 * You always see your own badge (grey unless you're listed); anyone listed shows their colour to every Vantage user,
 * and other Vantage players show grey once they check in with the server (see {@link Presence}).
 */
public final class Roles {
    private Roles() {}

    /** Every role, highest first. Colours are the text colours the white logo is tinted with. */
    public enum Role {
        OWNER("owner", 0xAA0000),     // dark red
        MANAGER("manager", 0xAA55FF), // purple
        DEV("dev", 0x55AAFF),         // light blue
        ADMIN("admin", 0xFF5555),     // light red
        MOD("mod", 0x55FF55),         // green
        CREATOR("creator", 0xFFFF55), // yellow: famous players and content creators
        TESTER("tester", 0xFFAA00),   // orange: beta testers
        PARTNER("partner", 0xFF55FF), // pink: partner servers and teams
        MEMBER("member", 0xAAAAAA);   // grey: everyone else on Vantage

        public final String key;
        public final int color;

        Role(String key, int color) {
            this.key = key;
            this.color = color;
        }
    }

    public static final String URL = "https://raw.githubusercontent.com/kwamix-cpu/vantage/main/roles.json";
    static final FontDescription FONT = new FontDescription.Resource(Identifier.fromNamespaceAndPath("vantage", "badge"));
    private static final String GLYPH = "";

    /** The logo with room for a check mark, the check mark, and one dot back and on. */
    private static final String CHECKED = "\uE200", CHECK = "\uE201", BACK = "\uE202", ON = "\uE203";
    private static final int CHECK_COLOR = 0x2EF27E;

    /** Lower-case in-game name to role. Swapped whole, so the render thread never sees half a list. */
    private static volatile Map<String, Role> byName = Map.of();
    /** The check-in server's address ("presence" in roles.json), or null for none. */
    private static volatile String presence;

    public static String presenceUrl() { return presence; }

    /** A staff member's own Mod Mode tag ("modmode" in roles.json): its text and colour (-1 for their role colour). */
    public record ModTag(String text, int color) {}

    /** Lower-case name to their Mod Mode tag style. Swapped whole. */
    private static volatile Map<String, ModTag> modTags = Map.of();

    /** This player's own Mod Mode tag style, or null for the standard MOD MODE. */
    public static ModTag modTag(String name) {
        return name == null ? null : modTags.get(name); // case-insensitive map: no lower-case copy every frame
    }

    public static void init() {
        load(bundled());
        Presence.init();
        ScheduledExecutorService ex = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "Vantage roles");
            t.setDaemon(true);
            return t;
        });
        ex.scheduleWithFixedDelay(() -> {
            vantage.net.Quiet.waitForBreak(5 * 60_000);
            fetch();
        }, 0, 10, TimeUnit.MINUTES);
    }

    /** Staff roles: owner, manager, dev, admin and mod. They can turn on Mod Mode. */
    public static boolean isStaff(Role r) {
        return r != null && r.ordinal() <= Role.MOD.ordinal();
    }

    /** Your own role from roles.json by your signed-in name (works on the title screen too), or null when you're not listed. */
    public static Role mine() {
        Minecraft mc = Minecraft.getInstance();
        String n = mc.player != null ? mc.player.getName().getString() : mc.getUser().getName();
        return n == null || vantage.remote.Hub.asPlayer ? null : roleNamed(n);
    }

    /** The role in roles.json, or a higher one given for a while (1.3.15-beta.4). */
    private static Role roleNamed(String name) {
        Role r = byName.get(name), t = vantage.remote.Live.role(name); // case-insensitive map: no lower-case copy every frame
        return r == null || t != null && t.ordinal() < r.ordinal() ? t : r;
    }

    /** The role a name is listed under in roles.json, or null. */
    public static Role listed(String name) {
        return name == null ? null : byName.get(name);
    }

    /** Use a roles.json the Staff page just saved, without waiting for the next fetch. */
    public static void useNow(JsonElement json) { load(json); }

        /** The role a player shows, or null for no badge. */
    public static Role roleOf(Player p) {
        return roleOf(p.getUUID(), p.getName().getString());
    }

    public static Role roleOf(java.util.UUID id, String name) {
        Role r = name == null ? null : roleNamed(name);
        if (r != null) return r;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getUUID().equals(id)) return Role.MEMBER;
        return Presence.isOnline(id) ? Role.MEMBER : null;
    }

    /** A tab list entry with the logo before the name (after any rank prefix the server puts there). */
    public static Component decorateTab(net.minecraft.client.multiplayer.PlayerInfo info, Component shown) {
        if (shown == null || info == null || !Prefs.Tweaks.ROLE_BADGES.on() || !Prefs.Tweaks.TAB_BADGES.on()) return shown;
        var profile = info.getProfile();
        if (profile == null) return shown;
        Role r = roleOf(profile.id(), profile.name());
        // the tab list asks for every name every frame while it's open: build each decorated name once
        Component own = label(r, profile.id(), profile.name());
        Deco d = tabDeco.get(info);
        long ver = textNamesVersion();
        if (d != null && d.ver == ver && d.stamp == own && (d.key == shown || d.key.equals(shown))) return d.out;
        Component use = own;
        if (use == null) {
            // Many servers fill the tab list with their own entries (custom layouts): the entry isn't the player,
            // its text just shows their name. Look for a Vantage player's name in it.
            String lower = shown.getString().toLowerCase(Locale.ROOT);
            for (Map.Entry<String, Named> e : textNames.entrySet()) {
                if (ServerTags.indexOfName(lower, e.getKey()) >= 0) { use = label(e.getValue().role, e.getValue().id, e.getKey()); break; }
            }
        }
        // 1.3.6-beta.23: the logo leads the whole entry, in front of any server rank, so it lines up for everyone
        Component out = use == null ? shown : Component.empty().append(use).append(own != null && shown.getString().equals(profile.name()) ? flairName(profile.name(), shown) : shown);
        if (tabDeco.size() > 2048) tabDeco.clear();
        tabDeco.put(info, new Deco(shown, own, ver, out));
        return out;
    }

    /** A decorated name, kept while what it was built from stays the same. Render thread only. */
    private record Deco(Object key, Object stamp, long ver, Component out) {}

    /** A name that should show a logo: its role, and the player's UUID when we know it (for their tier). */
    private record Named(Role role, java.util.UUID id) {}

    /** Lower-case names of everyone who should show a logo (you, listed roles, checked-in players), rebuilt each second. */
    private static Map<String, Named> textNames = Map.of();
    private static long textNamesAt;
    private static long textNamesVer;

    private static long textNamesVersion() {
        long now = System.currentTimeMillis();
        if (now - textNamesAt < 1000) return textNamesVer;
        textNamesAt = now;
        Map<String, Named> m = new java.util.HashMap<>();
        byName.forEach((n, r) -> m.put(n.toLowerCase(Locale.ROOT), new Named(r, null)));
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            String me = mc.player.getName().getString().toLowerCase(Locale.ROOT);
            Named listed = m.get(me);
            m.put(me, new Named(listed != null ? listed.role : Role.MEMBER, mc.player.getUUID()));
        }
        var conn = mc.getConnection();
        for (java.util.UUID id : Presence.onlineIds()) {
            String n = null;
            if (conn != null) {
                var pi = conn.getPlayerInfo(id);
                if (pi != null && pi.getProfile() != null) n = pi.getProfile().name();
            }
            if (n == null && mc.level != null) {
                var pl = mc.level.getPlayerByUUID(id);
                if (pl != null) n = pl.getName().getString();
            }
            if (n != null && !n.isEmpty()) {
                String key = n.toLowerCase(Locale.ROOT);
                Named listed = m.get(key);
                m.put(key, new Named(listed != null ? listed.role : Role.MEMBER, id));
            }
        }
        if (!m.equals(textNames)) {
            textNames = Map.copyOf(m);
            textNamesVer++;
        }
        return textNamesVer;
    }
    private static final Map<Object, Deco> tabDeco = new java.util.WeakHashMap<>();
    private static final Map<Object, Deco> tagDeco = new java.util.WeakHashMap<>();
    private static final Component[] BADGES = new Component[Role.values().length];

    /**
     * Built labels: one map per role, tier colours and separator, keyed by tier ("" for none). Asked for every player's
     * nametag every frame, so finding one builds no key text (1.3.7-beta.4: the key string was made every call).
     */
    @SuppressWarnings("unchecked")
    private static final Map<String, Component>[] LABELS = new Map[Role.values().length * 64];

    /**
     * What goes before a Vantage player's name: the logo in their role colour, then their tier like "HT3 | " when
     * they share one (see {@link TierTags}). The same object comes back while nothing changes, so callers can cache.
     * Null for no role.
     */
    public static Component label(Role r, java.util.UUID id) {
        return r == null ? null : label(r, TierTags.shown(id));
    }

    /** The logo and, when given, a tier: "logo HT3 | ". */
    public static Component label(Role r, String tier) {
        if (r == null) return null;
        int colors = Prefs.Tweaks.TIER_COLORS.i(), sep = Prefs.Tweaks.TIER_SEPARATOR.i();
        RoleLook own = vantage.remote.Live.look(r);
        if (own != null) {
            String k = r.ordinal() + ":" + colors + ":" + sep + ":" + tier;
            Looked was = LOOKED.get(k);
            long step = own.step();
            if (was != null && was.look == own && was.step == step) return was.out;
            MutableComponent m = start(r, false, -1);
            appendTier(m, r, tier);
            if (LOOKED.size() > 512) LOOKED.clear();
            LOOKED.put(k, new Looked(own, step, m));
            return m;
        }
        int slot = r.ordinal() * 64 + (colors & 7) * 8 + (sep & 7);
        Map<String, Component> built = LABELS[slot];
        if (built == null) LABELS[slot] = built = new java.util.concurrent.ConcurrentHashMap<>();
        String key = tier == null ? "" : tier;
        Component c = built.get(key);
        if (c != null) return c;
        net.minecraft.network.chat.MutableComponent m = Component.empty().append(badge(r)).append(" ");
        appendTier(m, r, tier);
        built.put(key, m);
        return m;
    }

    /** The same with the check mark verified players have on their logo. */
    public static Component label(Role r, String tier, boolean verified) {
        if (r == null || !verified) return label(r, tier);
        MutableComponent m = start(r, true, -1);
        appendTier(m, r, tier);
        return m;
    }

    /** What was built for a role the owner gave a look, at one moment. */
    private record Looked(RoleLook look, long step, Component out) {}

    private static final Map<String, Looked> LOOKED = new java.util.concurrent.ConcurrentHashMap<>();

    /** The logo or the role's own icon, and its word when it shows one. verified: with a check mark. rainbow: the colour animated flair has now, or -1. */
    private static MutableComponent start(Role r, boolean verified, int rainbow) {
        MutableComponent m = Component.empty();
        if (verified) m.append(checked(r, rainbow));
        else m.append(rainbow < 0 ? badge(r) : glyph(GLYPH, rainbow)).append(" ");
        if (rainbow >= 0) return m;
        RoleLook own = vantage.remote.Live.look(r);
        if (own != null && !own.text().isEmpty()) m.append(own.letters(own.step())).append(" ");
        return m;
    }

    private static void appendTier(MutableComponent m, Role r, String tier) {
        if (tier == null) return;
        int colors = Prefs.Tweaks.TIER_COLORS.i(), sep = Prefs.Tweaks.TIER_SEPARATOR.i();
        int col = colors == 1 ? color(r) : colors == 2 ? 0xFFFFFF : TierTags.color(tier);
        Style ts = Style.EMPTY.withColor(col), gray = Style.EMPTY.withColor(0xAAAAAA);
        switch (sep) {
            case 1 -> m.append(Component.literal(tier).withStyle(ts)).append(Component.literal(" \u2022 ").withStyle(gray));
            case 2 -> m.append(Component.literal("[").withStyle(gray)).append(Component.literal(tier).withStyle(ts))
                    .append(Component.literal("] ").withStyle(gray));
            case 3 -> m.append(Component.literal(tier + " ").withStyle(ts));
            default -> m.append(Component.literal(tier).withStyle(ts)).append(Component.literal(" | ").withStyle(gray));
        }
    }

    // ------------------------------------------------------------------ tags and flair (roles.json)

    /** A name tag badge the owner gave a player ("tags": {"Name": {"text": "OG", "color": "#FFAA00"}}). */
    public record Tag(String text, int color, RoleLook look) {
        public Tag(String text, int color) { this(text, color, RoleLook.of(text, color, null)); }
    }

    /** The colour a role has now: its own, or the one the owner gave it. */
    public static int color(Role r) { RoleLook b = vantage.remote.Live.look(r); return b == null ? r.color : b.color(); }

    /** Owner flair ("flair": {"Name": {"animated": true, "name": "#FF5555", "banner": "Founder"}}). */
    public record Flair(boolean animated, int nameColor, String banner) {}

    private static volatile Map<String, Tag> tags = Map.of();
    private static volatile Map<String, Flair> flairs = Map.of();

    public static Tag tagOf(String name) {
        if (name == null) return null;
        Tag t = tags.get(name);
        return t != null ? t : vantage.remote.Live.tag(name);
    }

    public static Flair flairOf(String name) { return name == null ? null : flairs.get(name); }

    /** The colour a name with flair is drawn in right now (animated flair cycles), or -1. */
    public static int flairColor(String name) {
        Flair f = flairOf(name);
        if (f == null) return -1;
        if (f.animated && f.nameColor < 0) return rainbow(System.currentTimeMillis() / 100);
        return f.nameColor;
    }

    private static int rainbow(long step) {
        float h = (step % 40) / 40f;
        return java.awt.Color.HSBtoRGB(h, 0.65f, 1f) & 0xFFFFFF;
    }

    /** Built labels with a tag or animated badge, per name: {base label, time step, tag, result}. */
    private static final Map<String, Object[]> EXTRA = new java.util.concurrent.ConcurrentHashMap<>();

    /** Like {@link #label(Role, java.util.UUID)}, plus the player's tag and animated flair badge. */
    public static Component label(Role r, java.util.UUID id, String name) {
        Component base = label(r, id);
        if (base == null || name == null) return base;
        Tag t = tagOf(name);
        Flair f = flairOf(name);
        boolean anim = f != null && f.animated;
        String clan = Prefs.Community.CLAN_TAGS.on() ? vantage.remote.Live.clan(id) : null;
        boolean real = vantage.remote.Live.verified(name);
        if (t == null && !anim && clan == null && !real) return base;
        long step = anim ? System.currentTimeMillis() / 100 : t == null ? 0 : t.look.step();
        String key = name.toLowerCase(Locale.ROOT);
        Object[] c = EXTRA.get(key);
        if (c != null && c[0] == base && (long) c[1] == step && c[2] == t && java.util.Objects.equals(c[4], clan) && (boolean) c[5] == real) return (Component) c[3];
        MutableComponent m = start(r, real, anim ? rainbow(step) : -1);
        if (clan != null) m.append(Component.literal("[" + clan + "] ").withStyle(Style.EMPTY.withColor(0xAAAAAA)));
        if (t != null) m.append(t.look.draw(step)).append(" ");
        appendTier(m, r, TierTags.shown(id));
        if (EXTRA.size() > 512) EXTRA.clear();
        EXTRA.put(key, new Object[]{base, step, t, m, clan, real});
        return m;
    }

    /** The name itself, in the flair colour when the player has one. */
    private static Component flairName(String plain, Component name) {
        int c = flairColor(plain);
        if (c < 0) { Tag t = tagOf(plain); c = t == null ? -1 : t.look.nameColor(); }
        if (c < 0 && roleNamed(plain) instanceof Role r && vantage.remote.Live.look(r) instanceof RoleLook b) c = b.nameColor();
        if (c < 0) return name;
        return Component.literal(name.getString()).withStyle(Style.EMPTY.withColor(c));
    }

    private static MutableComponent glyph(String g, int color) { return Component.literal(g).withStyle(Style.EMPTY.withFont(FONT).withColor(color)); }

    /** The logo, or the role's own icon, with a green check mark over its top right corner, and the space after it. The logo makes room for the check. */
    private static Component checked(Role r, int rainbow) {
        RoleLook own = vantage.remote.Live.look(r);
        Component icon = own == null || rainbow >= 0 ? null : own.iconAt(own.step());
        int back = icon == null ? 9 : Minecraft.getInstance().font.width(icon);   // to where the icon started; the logo is 9 wide
        if (icon == null) icon = glyph(CHECKED, rainbow >= 0 ? rainbow : own != null ? own.at(0, own.step()) : r.color);
        return Component.empty().append(icon).append(glyph(BACK.repeat(back) + CHECK + ON, CHECK_COLOR));
    }

    /** The logo tinted for a role. */
    public static Component badge(Role r) {
        RoleLook own = vantage.remote.Live.look(r);
        if (own != null) {
            Component i = own.iconAt(own.step());
            return i != null ? i : Component.literal(GLYPH).withStyle(Style.EMPTY.withFont(FONT).withColor(own.at(0, own.step())));
        }
        Component b = BADGES[r.ordinal()];
        if (b == null) BADGES[r.ordinal()] = b = Component.literal(GLYPH).withStyle(Style.EMPTY.withFont(FONT).withColor(r.color));
        return b;
    }

    /**
     * How a role that's being made looks in front of a name, for the designer. base: the role it changes, or null for one of your own.
     * tier: an example of a skill tier, or null.
     */
    public static Component example(RoleLook look, Role base, String name, String tier) {
        long step = look.step();
        MutableComponent m = Component.empty();
        if (base == null) m.append(badge(Role.MEMBER)).append(" ").append(look.draw(step)).append(" ");
        else {
            Component i = look.iconAt(step);
            m.append(i != null ? i : Component.literal(GLYPH).withStyle(Style.EMPTY.withFont(FONT).withColor(look.at(0, step)))).append(" ");
            if (!look.text().isEmpty()) m.append(look.letters(step)).append(" ");
        }
        appendTier(m, base == null ? Role.MEMBER : base, tier);
        return m.append(look.nameColor() < 0 ? Component.literal(name) : Component.literal(name).withStyle(Style.EMPTY.withColor(look.nameColor())));
    }

    /**
     * The nametag with the logo in front, or the nametag as it was. Works for the game's own player tags and for tags
     * the server draws itself (an armour stand riding or standing over the player; see {@link ServerTags}).
     */
    public static Component decorate(Entity e, Component name) {
        if (name == null || !Prefs.Tweaks.ROLE_BADGES.on()) return name;
        if (e instanceof Player p) {
            if (ServerTags.hasServerTag(p)) return name; // the logo is in the server's tag already
            Role r = roleOf(p);
            if (r == null) return name;
            // 1.3.7-beta.4: the same decorated name comes back while the name and logo stay the same, so the game
            // keeps its text layout and health / ping after the name isn't rebuilt every frame
            String plain = p.getName().getString();
            Component l = label(r, p.getUUID(), plain);
            Deco d = tagDeco.get(e);
            if (d != null && d.stamp == l && (d.key == name || d.key.equals(name)) && flairOf(plain) == null) return d.out;
            if (tagDeco.size() > 4096) tagDeco.clear();
            Component out = Component.empty().append(l).append(name.getString().equals(plain) ? flairName(plain, name) : name);
            tagDeco.put(e, new Deco(name, l, 0, out));
            return out;
        }
        // named mobs, armour stands and other tags: their custom name stays the same object until it changes
        Component key = e.getCustomName();
        Player owner = ServerTags.ownerOf(e, key, name);
        if (owner == null) return name;
        Role r = roleOf(owner);
        if (r == null) return name;
        ServerTags.markSeen(owner);
        Component l = label(r, owner.getUUID(), owner.getName().getString());
        if (key == null) return ServerTags.insert(name, owner.getName().getString(), l);
        Deco d = tagDeco.get(e);
        if (d != null && d.key == key && d.stamp == l) return d.out;
        if (tagDeco.size() > 4096) tagDeco.clear();
        Component out = ServerTags.insert(name, owner.getName().getString(), l);
        tagDeco.put(e, new Deco(key, l, 0, out));
        return out;
    }

    /** For a server's text display: the role whose logo goes in it (null for none), and marks the owner as having a server tag. */
    public static Role roleForTag(Entity e, Component text) {
        if (text == null || !Prefs.Tweaks.ROLE_BADGES.on()) return null;
        Player owner = ServerTags.ownerOf(e, text, text);
        if (owner == null) return null;
        ServerTags.markSeen(owner);
        return roleOf(owner);
    }

    /** One client for every fetch: each new one starts its own threads, which then hang around until collected. */
    private static HttpClient http;

    private static void fetch() {
        try {
            if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
            HttpRequest req = HttpRequest.newBuilder(URI.create(URL)).timeout(Duration.ofSeconds(15))
                    .header("User-Agent", "Vantage").GET().build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 200) load(JsonParser.parseString(res.body()));
        } catch (Throwable t) {
            Vantage.LOG.debug("couldn't fetch Vantage roles, keeping the last list", t);
        }
    }

    private static JsonElement bundled() {
        try (InputStream in = Roles.class.getResourceAsStream("/assets/vantage/roles.json")) {
            if (in != null) return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (Throwable t) {
            Vantage.LOG.debug("couldn't read the bundled roles", t);
        }
        return new JsonObject();
    }

    private static void load(JsonElement json) {
        byName = parse(json);
        modTags = parseModTags(json);
        tags = parseTags(json);
        flairs = parseFlair(json);
        String p = null;
        if (json != null && json.isJsonObject() && json.getAsJsonObject().get("presence") instanceof JsonElement e
                && e.isJsonPrimitive()) {
            String s = e.getAsString().trim();
            if (s.startsWith("https://")) p = s;
        }
        // for testing against a local server: -Dvantage.presence=http://127.0.0.1:8787
        String override = System.getProperty("vantage.presence");
        if (override != null && !override.isBlank()) p = override.trim();
        presence = p;
    }

    /** "modmode": {"Name": {"text": "OWNER MODE", "color": "#AA0000"}}. Text is plain, at most 24 characters. */
    static Map<String, ModTag> parseModTags(JsonElement json) {
        Map<String, ModTag> out = new HashMap<>();
        if (json == null || !json.isJsonObject() || !(json.getAsJsonObject().get("modmode") instanceof JsonObject m)) return Map.of();
        for (Map.Entry<String, JsonElement> e : m.entrySet()) {
            if (!(e.getValue() instanceof JsonObject o)) continue;
            String text = o.get("text") instanceof JsonElement t && t.isJsonPrimitive() ? t.getAsString().replace('\u00a7', ' ').trim() : "";
            if (text.length() > 24) text = text.substring(0, 24);
            int color = -1;
            if (o.get("color") instanceof JsonElement c && c.isJsonPrimitive()) {
                try {
                    color = Integer.parseInt(c.getAsString().replace("#", "").trim(), 16) & 0xFFFFFF;
                } catch (NumberFormatException ignored) {
                }
            }
            out.put(e.getKey().toLowerCase(Locale.ROOT), new ModTag(text.isEmpty() ? "MOD MODE" : text, color));
        }
        Map<String, ModTag> any = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        any.putAll(out);
        return java.util.Collections.unmodifiableMap(any);
    }

    private static int color(JsonElement c, int def) {
        if (c == null || !c.isJsonPrimitive()) return def;
        try {
            return Integer.parseInt(c.getAsString().replace("#", "").trim(), 16) & 0xFFFFFF;
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static <T> Map<String, T> caseless(Map<String, T> m) {
        Map<String, T> any = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        any.putAll(m);
        return java.util.Collections.unmodifiableMap(any);
    }

    /** "tags": {"Name": {"text": "OG", "color": "#FFAA00"}}. Plain text, at most 12 characters. */
    static Map<String, Tag> parseTags(JsonElement json) {
        Map<String, Tag> out = new HashMap<>();
        if (json == null || !json.isJsonObject() || !(json.getAsJsonObject().get("tags") instanceof JsonObject m)) return Map.of();
        for (Map.Entry<String, JsonElement> e : m.entrySet()) {
            if (!(e.getValue() instanceof JsonObject o) || !(o.get("text") instanceof JsonElement t) || !t.isJsonPrimitive()) continue;
            String text = t.getAsString().replace('\u00a7', ' ').trim();
            if (text.isEmpty()) continue;
            if (text.length() > 12) text = text.substring(0, 12);
            out.put(e.getKey(), new Tag(text, color(o.get("color"), 0xFFFFFF)));
        }
        return caseless(out);
    }

    /** "flair": {"Name": {"animated": true, "name": "#FF5555", "banner": "Founder"}}. */
    static Map<String, Flair> parseFlair(JsonElement json) {
        Map<String, Flair> out = new HashMap<>();
        if (json == null || !json.isJsonObject() || !(json.getAsJsonObject().get("flair") instanceof JsonObject m)) return Map.of();
        for (Map.Entry<String, JsonElement> e : m.entrySet()) {
            if (!(e.getValue() instanceof JsonObject o)) continue;
            boolean anim = o.get("animated") instanceof JsonElement a && a.isJsonPrimitive() && a.getAsBoolean();
            String banner = o.get("banner") instanceof JsonElement b && b.isJsonPrimitive() ? b.getAsString().replace('\u00a7', ' ').trim() : "";
            if (banner.length() > 48) banner = banner.substring(0, 48);
            out.put(e.getKey(), new Flair(anim, color(o.get("name"), -1), banner));
        }
        return caseless(out);
    }

    /** { "owner": ["Name"], "dev": [...], ... }. A name in two lists keeps the higher role. */
    static Map<String, Role> parse(JsonElement json) {
        Map<String, Role> out = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        if (json == null || !json.isJsonObject()) return out;
        JsonObject o = json.getAsJsonObject();
        Role[] all = Role.values();
        for (int i = all.length - 1; i >= 0; i--) {
            JsonElement list = o.get(all[i].key);
            if (list == null || !list.isJsonArray()) continue;
            for (JsonElement n : list.getAsJsonArray()) {
                if (n.isJsonPrimitive()) out.put(n.getAsString().trim().toLowerCase(Locale.ROOT), all[i]);
            }
        }
        return java.util.Collections.unmodifiableMap(out);
    }
}
