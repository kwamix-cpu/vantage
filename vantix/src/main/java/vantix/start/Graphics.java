package vantix.start;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.LanguageAdapter;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.SemanticVersion;
import net.fabricmc.loader.api.VersionParsingException;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * Chooses between Vulkan and OpenGL for those who haven't: Vulkan with a graphics card of its own or an Apple chip,
 * else OpenGL. What the player picks always wins. When a start with Vulkan goes wrong it's back to OpenGL.
 * The loader makes one of this before anything else, because the mixins of Iris already look at the choice.
 * Before Minecraft 26 the game has no Vulkan of its own, so there it's this that remembers the option too.
 */
public final class Graphics implements LanguageAdapter {
    static final Logger LOG = LoggerFactory.getLogger("Vantix");
    private static final String KEY = "preferredGraphicsBackend:", VERSION = "version:";
    /** Options from before this version of the save format get their choice thrown away by the game. */
    private static final int KEPT_SINCE = 4892;
    private static final long MONTH = 30L * 24 * 60 * 60 * 1000;

    /** What's remembered in {@code vantix/graphics.properties}. */
    private static final Properties KNOWN = new Properties();
    /** Whether the choice changed for someone who had played before, so that they're told. */
    public static boolean changed;
    /** Set when the last start with Vulkan didn't finish: this one is without. */
    public static boolean without;
    /** What to set the option to again because the game throws it away, or null. */
    public static @Nullable String again;

    /** The choice, in what's remembered. Nothing there means it's still open. */
    private static final String CHOICE = "choice";
    /** We switched to Vulkan and it hasn't been seen working. */
    private static final String FRESH = "vulkan";
    /** There was no graphics card for Vulkan, so we chose OpenGL. */
    private static final String PLAIN = "opengl";
    /** Settled: whatever is set now is what the player wants. */
    private static final String DONE = "done";
    /** Vulkan didn't work. Only the player can turn it on again. */
    private static final String FAILED = "failed";

    static {
        try (InputStream in = Files.newInputStream(file())) {
            KNOWN.load(in);
        } catch (IOException | IllegalArgumentException e) {
            before();
        }
    }

    public Graphics() {
        try {
            if (HERE) choose();
        } catch (Exception e) {
            LOG.warn("Couldn't choose between Vulkan and OpenGL, the game does", e);
        }
    }

    /** Whether this version of the game has both. */
    static final boolean HERE = here();

    private static boolean here() {
        try {
            var game = FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion();
            return game.compareTo(SemanticVersion.parse("26.0-")) >= 0;
        } catch (VersionParsingException | RuntimeException e) {
            return false;
        }
    }

    private static Path game(String name) { return FabricLoader.getInstance().getGameDir().resolve(name); }

    private static Path file() { return game("vantix").resolve("graphics.properties"); }

    /** What the engine remembered up to beta 16. */
    private static void before() {
        try {
            String was = Files.readString(game("polydium").resolve("auto-vulkan")).strip();
            KNOWN.setProperty(CHOICE, switch (was) {
                case "vulkan-failed", "failed" -> FAILED;
                case "opengl" -> PLAIN;
                case "" -> FRESH;
                default -> DONE;
            });
        } catch (IOException ignored) {
            // new here
        }
    }

    static boolean is(String key) { return KNOWN.containsKey(key); }

    static String get(String key) { return KNOWN.getProperty(key, ""); }

    /** Remembers something, or forgets it when that's null. */
    static synchronized void put(String key, @Nullable String value) {
        if (value == null ? KNOWN.remove(key) == null : value.equals(KNOWN.put(key, value))) return;
        try {
            Path to = file(), next = to.resolveSibling("graphics.properties.new");
            Files.createDirectories(to.getParent());
            try (OutputStream out = Files.newOutputStream(next)) {
                KNOWN.store(out, "What Vantix knows about Vulkan and OpenGL here. Delete this file to have it choose again.");
            }
            Files.move(next, to, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOG.warn("Couldn't write down the choice between Vulkan and OpenGL", e);
        }
    }

    // choosing

    static void choose() throws IOException {
        Path options = game("options.txt");
        if (Files.isSymbolicLink(options) && !Files.exists(options)) return;
        boolean exists = Files.exists(options);
        if (exists) options = options.toRealPath();
        List<String> lines = new ArrayList<>(exists ? Files.readAllLines(options) : pack());
        if (lines.contains("startedCleanly:false")) {
            broken(options, lines);
            return;
        }
        int version = 0;
        String set = null;
        for (String line : lines) {
            if (line.startsWith(VERSION)) version = Integer.parseInt(line.substring(VERSION.length()).strip());
            else if (line.startsWith(KEY)) set = value(line);
        }
        String choice = get(CHOICE);
        if (!lines.isEmpty() && version < KEPT_SINCE) {
            // last played with an older version, which doesn't know the option
            if (choice.equals(DONE) && is("picked")) again = get("picked");
            return;
        }
        boolean open = set == null || set.equals("default");
        // no choice of the player's, so a new graphics card may change it
        boolean better = choice.equals(PLAIN) && PLAIN.equals(set) && Boolean.TRUE.equals(able());
        if (!better && (!open || !choice.isEmpty())) return;
        Boolean able = able();
        // the names of the graphics cards can't be found out this early. {@link Cards} does it in a moment
        if (able == null) return;
        // without a word about their shaders they'd be gone
        if (able && Iris.lost()) return;
        write(options, lines, able ? "vulkan" : "opengl");
        put(CHOICE, able ? FRESH : PLAIN);
        changed = exists && able;
    }

    private static String value(String line) { return line.substring(KEY.length()).replace("\"", "").strip(); }

    private static void write(Path options, List<String> lines, String api) throws IOException {
        if (lines.isEmpty()) lines.add(VERSION + KEPT_SINCE);
        lines.removeIf(line -> line.startsWith(KEY));
        lines.add(KEY + '"' + api + '"');
        Path next = options.resolveSibling("options.txt.vantix");
        Files.write(next, lines);
        Files.move(next, options, StandardCopyOption.REPLACE_EXISTING);
    }

    /** The options a modpack brings for the first start. The mods that put them in place don't when there are some already. */
    private static List<String> pack() throws IOException {
        for (Path p : packs()) {
            Path file = FabricLoader.getInstance().getConfigDir().resolve(p).resolve("options.txt");
            // that mod puts the keys in place by itself
            if (Files.exists(file)) return Files.readAllLines(file).stream().filter(l -> !p.equals(Path.of("defaultoptions")) || !l.startsWith("key_")).toList();
        }
        return List.of();
    }

    /** Where in the config folder it has them, depending on the mod. */
    private static List<Path> packs() {
        FabricLoader loader = FabricLoader.getInstance();
        List<Path> from = new ArrayList<>();
        if (loader.isModLoaded("yosbr")) from.add(Path.of("yosbr"));
        if (loader.isModLoaded("config_manager")) from.add(Path.of("modpack_defaults"));
        if (loader.isModLoaded("defaultoptions")) {
            from.add(Path.of("defaultoptions", "extra"));
            from.add(Path.of("defaultoptions"));
        }
        return from;
    }

    /** Whether Vulkan is likely to be faster here. Null when that isn't known yet. */
    static @Nullable Boolean able() {
        String told = System.getProperty("vantix.vulkan.able");
        if (told != null) return Boolean.parseBoolean(told);
        // it shows overlays on a second window that's hidden from recordings, which only works with OpenGL
        if (FabricLoader.getInstance().isModLoaded("streamproof")) return false;
        if (apple()) return true;
        try {
            if (System.currentTimeMillis() - Long.parseLong(get("cardSeen")) < MONTH) return get("card").equals("dedicated");
        } catch (NumberFormatException ignored) {
            // never looked
        }
        return null;
    }

    static boolean apple() { return System.getProperty("os.name", "").startsWith("Mac") && "aarch64".equals(System.getProperty("os.arch")); }

    static void cards(boolean dedicated) {
        put("card", dedicated ? "dedicated" : "other");
        put("cardSeen", Long.toString(System.currentTimeMillis()));
    }

    // versions of the game without the option

    /** What the option is set to there. */
    private static final String API = "api";
    private static @Nullable Boolean ours;

    /** What the option is set to: default, opengl or vulkan. */
    public static String api() { return is(API) ? get(API) : "default"; }

    /** The player changed it. */
    public static void api(String to) {
        put(API, to);
        saved(to);
    }

    /** Whether this start is with a Vulkan that isn't the game's. It's found out when first asked and stays that way. */
    public static synchronized boolean ours() {
        if (ours != null) return ours;
        String told = System.getProperty("vantix.vulkan");
        if (told != null) return ours = !HERE && !told.equals("false");
        ours = false;
        if (HERE || Fits.not() != null) return false;
        try {
            Cards.look();
            chooseOurs();
        } catch (IOException | RuntimeException e) {
            LOG.warn("Couldn't choose between Vulkan and OpenGL", e);
        }
        saw(api());
        return ours = api().equals("vulkan") && !without;
    }

    /** Whether that's Vantix's own, and not the engine's, which is still there for some mods. */
    public static boolean own() { return ours() && !Fits.engine(); }

    /** Vulkan didn't get to work, or not on the right card: what the option is from now on. */
    public static void insteadOfVulkan(String to) {
        put(API, to);
        saw(to);
    }

    /** Why there's no Vulkan with the mods that are here, or null. */
    public static @Nullable String not() { return Fits.not(); }

    private static void chooseOurs() throws IOException {
        Path options = game("options.txt");
        boolean exists = Files.exists(options);
        if (!is(API)) put(API, former());
        if (is("starting")) {
            String report = exists ? report(options) : null;
            if (report != null && report.contains("insufficient memory for the Java Runtime")) clean();
            else if (giveUp()) put(API, "default");
        }
        boolean better = get(CHOICE).equals(PLAIN) && api().equals("opengl") && Boolean.TRUE.equals(able());
        if (!better && (!api().equals("default") || !get(CHOICE).isEmpty())) return;
        Boolean able = able();
        if (able == null || able && Iris.lost()) return;
        put(API, able ? "vulkan" : "opengl");
        put(CHOICE, able ? FRESH : PLAIN);
        changed = exists && able;
    }

    /** What was set up to beta 17, or what a modpack brings. */
    private static String former() throws IOException {
        List<Path> from = new ArrayList<>(List.of(game("")));
        for (Path p : packs()) from.add(FabricLoader.getInstance().getConfigDir().resolve(p));
        for (Path p : from) {
            Path file = p.resolve("polydium").resolve("graphics-api");
            if (!Files.exists(file)) continue;
            String api = Files.readString(file).strip();
            if (List.of("vulkan", "opengl").contains(api)) return api;
        }
        return "default";
    }

    // starts that went wrong

    /** The last start never got to the end. When a driver took the whole program down there's a report about it. */
    private static void broken(Path options, List<String> lines) throws IOException {
        String report = report(options);
        if (report == null) return;
        if (report.contains("insufficient memory for the Java Runtime")) {
            // nothing to do with graphics
            clean();
            lines.replaceAll(line -> line.equals("startedCleanly:false") ? "startedCleanly:true" : line);
            Files.write(options, lines);
        } else if (report.contains("SDL_GL_LoadLibrary") && !get(CHOICE).equals(FAILED) && lines.stream().noneMatch(l -> l.startsWith(KEY) && !value(l).equals("default") && !get(CHOICE).equals(PLAIN))) {
            LOG.warn("The last start crashed in the OpenGL driver, so this one is with Vulkan");
            write(options, lines, "vulkan");
            put(CHOICE, FRESH);
            changed = true;
        }
    }

    /** What Java wrote about its own crash since the options were last saved. */
    private static @Nullable String report(Path options) throws IOException {
        var since = Files.getLastModifiedTime(options);
        try (var all = Files.list(game(""))) {
            for (Path p : (Iterable<Path>) all::iterator) {
                String name = p.getFileName().toString();
                if (name.startsWith("hs_err_pid") && name.endsWith(".log") && Files.getLastModifiedTime(p).compareTo(since) >= 0)
                    return new String(Files.readAllBytes(p), StandardCharsets.ISO_8859_1);
            }
        }
        return null;
    }

    /** The game is about to turn Vulkan off because the last start didn't finish. False when it shouldn't. */
    public static boolean giveUp() {
        if (!is("starting")) {
            LOG.info("The start that didn't finish wasn't with Vulkan, so that stays on");
            return false;
        }
        without = true;
        put("starting", null);
        if (is("worked")) {
            LOG.warn("The last start with Vulkan didn't finish. It has worked before, so it's only off this time");
            // twice in a row is enough
            put("worked", null);
            return false;
        }
        failed("the last start with it didn't finish");
        return true;
    }

    private static void failed(String why) {
        LOG.warn("Vulkan is off from now on: {}", why);
        put(CHOICE, FAILED);
        put("picked", null);
        changed = true;
    }

    public static boolean failed() { return get(CHOICE).equals(FAILED); }

    /** Called right before a way to draw is started. */
    public static void starting(boolean vulkan) { put("starting", vulkan ? "vulkan" : null); }

    /** It ended, or got as far as it has to. */
    public static void clean() { put("starting", null); }

    /**
     * Drawing works with this now. Returns what to set the option to when we had switched to Vulkan and that isn't what
     * we got: a card may have no driver for it, or it was started on the slower card.
     */
    public static @Nullable String started(boolean vulkan, boolean slower, String name) {
        if (without || !get(CHOICE).equals(FRESH)) return null;
        if (!vulkan) {
            failed("it couldn't be started, " + name + " is used");
            return "default";
        }
        if (slower && !apple()) {
            failed("it would use the slower " + name);
            return "opengl";
        }
        put(CHOICE, DONE);
        put("picked", "vulkan");
        return null;
    }

    /** The game has loaded. */
    public static void loaded(boolean vulkan) {
        clean();
        if (vulkan) put("worked", "true");
    }

    /** What the option was when it was last looked at. */
    private static @Nullable String option;

    /** The option was changed by the game or by us, not by the player. */
    public static void saw(String api) { option = api; }

    /** The options are saved. When this one is different from before, the player changed it. */
    public static void saved(String api) {
        if (option == null || option.equals(api)) return;
        option = api;
        put(CHOICE, DONE);
        put("picked", api.equals("default") ? null : api);
        Expected.asked(api);
    }

    /** Whether something went wrong while drawing or starting to, and not somewhere else. */
    public static boolean drawing(@Nullable Throwable t) {
        for (int i = 0; t != null && i < 32; t = t.getCause(), i++) for (StackTraceElement e : t.getStackTrace()) {
            String c = e.getClassName().toLowerCase(Locale.ROOT);
            // called back for a key or the mouse, and what's below that only waits for one
            if (c.startsWith("org.lwjgl.sdl.sdlevents") || c.equals("org.lwjgl.glfw.glfw") && e.getMethodName().contains("Events")) break;
            if (c.contains("vulkan") || c.contains("blaze3d") || c.contains("renderpearl")) return true;
        }
        return false;
    }

    @Override public <T> T create(ModContainer mod, String value, Class<T> type) { throw new UnsupportedOperationException(); }
}
