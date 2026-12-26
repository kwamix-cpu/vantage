package vantage.ui.pages;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import vantage.badge.CapeArt;
import vantage.badge.CapePictures;
import vantage.ui.CapeWidgets;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.MoreWidgets;
import vantage.ui.Theme;
import vantage.ui.Widget;
import vantage.ui.Widgets;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

import static vantage.ui.pages.StaffTools.args;
import static vantage.ui.pages.StaffTools.bool;
import static vantage.ui.pages.StaffTools.num;
import static vantage.ui.pages.StaffTools.str;

/** The parts a cape is designed in (1.3.15-beta.10). The cape being made is {@link StaffCreate#draft}. */
final class CapeDesigner {
    private CapeDesigner() {}

    static final String[] STEPS = {"Start from", "Picture", "Colours", "Pattern", "Symbols and text", "Draw", "Edge", "Animation", "Cloth and wings", "Who and when"};
    private static final int PICTURE = 1;

    private static int picked;   // which symbol or words are being changed

    /** A cape was opened, or a new one started. */
    static void start(JsonObject c, boolean fresh) {
        if (fresh) for (Object[] o : new Object[][]{{"a", "#22C3E6"}, {"b", "#1D4ED8"}, {"c", "#FFFFFF"}, {"style", "Fade"}, {"ec", "#FFFFFF"}, {"folds", 35}, {"dark", 25}, {"cloth", 30}, {"wings", "Same"}})
            if (o[1] instanceof Integer n) c.addProperty((String) o[0], n); else c.addProperty((String) o[0], (String) o[1]);
        for (String[] k : new String[][]{{"a", "#22C3E6"}, {"b", "#1E293B"}, {"c", "#FFFFFF"}, {"ec", "#FFFFFF"}, {"style", "Plain"}}) if (str(c, k[0]).isEmpty()) c.addProperty(k[0], k[1]);
        CapeArt.modern(c);
        picked = 0;
        history.clear();
        history.add(c.toString());
        at = 0;
    }

    private static JsonObject cape() { return StaffCreate.draft(); }

    static void part(MenuScreen s, Layout l, int step) {
        l.card(null, null);
        switch (step) {
            case 0 -> from(s, l);
            case PICTURE -> picture(s, l);
            case 2 -> colours(s, l);
            case 3 -> pattern(s, l);
            case 4 -> symbols(s, l);
            case 5 -> draw(s, l);
            case 6 -> edge(s, l);
            case 7 -> animation(s, l);
            default -> cloth(s, l);
        }
        l.end();
    }

    // ------------------------------------------------------------------ undo

    private static final List<String> history = new ArrayList<>();
    private static int at;
    private static String seen = "";
    private static long seenAt;

    /** The cape as it is now. Asked for on every frame, so it also notices changes: one that's stayed for a moment can be undone. */
    private static JsonObject watched() {
        String now = cape().toString();
        long t = System.currentTimeMillis();
        if (!now.equals(seen)) { seen = now; seenAt = t; }
        else if (t - seenAt > 300) keep(now);
        return cape();
    }

    private static void keep(String now) {
        if (history.isEmpty() || now.equals(history.get(at))) return;
        while (history.size() > at + 1) history.remove(history.size() - 1);
        history.add(now);
        if (history.size() > 100) history.remove(0);
        at = history.size() - 1;
    }

    private static void go(MenuScreen s, int by) {
        keep(cape().toString());
        if (at + by < 0 || at + by >= history.size()) return;
        at += by;
        StaffCreate.draft(JsonParser.parseString(history.get(at)).getAsJsonObject());
        s.requestRebuild();
    }

    private static boolean wings;

    /** The game only knows its items, and so the elytra, once you're in a world. */
    private static boolean inWorld() { return net.minecraft.client.Minecraft.getInstance().level != null; }

    /** You wearing it, and undo. */
    static void side(MenuScreen s, Layout l) {
        l.add(new MoreWidgets.Player(166, CapeDesigner::watched).wings(() -> wings && inWorld()));
        l.row(new Widgets.Button(() -> "Undo", Theme.Icon.LEFT, false, () -> at > 0 || !cape().toString().equals(history.get(at)), () -> go(s, -1)),
                new Widgets.Button(() -> "Redo", Theme.Icon.RIGHT, false, () -> at < history.size() - 1, () -> go(s, 1)));
        l.add(new Widgets.Button(() -> !inWorld() ? "Elytra: join a world" : wings ? "Show the cape" : "Show the elytra", Theme.Icon.SWAP, false, CapeDesigner::inWorld, () -> wings = !wings));
    }

    // ------------------------------------------------------------------ what the parts are made of

    /** A slider for one number of o. */
    private static Widget slider(JsonObject o, String k, String name, String what, int def, int least, int most, int step, String unit) {
        Supplier<Long> now = () -> o.has(k) ? num(o, k) : def;
        return new Widgets.NumberRow(name, what, () -> Math.max(0, Math.min(1, (now.get() - least) / (float) (most - least))), () -> now.get() + unit,
                v -> o.addProperty(k, least + (int) Math.round(v * (most - least) / step) * step), () -> {});
    }

    private static void chips(MenuScreen s, Layout l, JsonObject o, String k, String name, String... names) {
        l.add(new Widgets.Heading(name, null));
        l.add(new Widgets.Chips(names, () -> Math.max(0, List.of(names).indexOf(str(o, k))), i -> { o.addProperty(k, names[i]); s.requestRebuild(); }));
    }

    private static Widget colour(JsonObject o, String k, String name) { return new MoreWidgets.ColorPick(name, () -> str(o, k), v -> o.addProperty(k, v), false); }

    private static Widget onOff(MenuScreen s, JsonObject o, String k, String name) { return new Widgets.SwitchRow(name, "", () -> bool(o, k), () -> { o.addProperty(k, !bool(o, k)); s.requestRebuild(); }); }

    // ------------------------------------------------------------------ the parts

    /** Designs to start from: a name, then everything that isn't a new cape's usual. */
    private static final String[][] DESIGNS = {
            {"Ocean", "{a:'#22C3E6',b:'#1D4ED8',style:'Waves',shine:25}"},
            {"Fire", "{a:'#1A0A0A',b:'#EF4444',c:'#FACC15',style:'Flames',ps:110}"},
            {"Royal", "{a:'#5B21B6',b:'#7C3AED',style:'Diamonds',ew:7,ec:'#FFAA00',layers:[{k:'symbol',v:'Crown',col:'#FFAA00',x:50,y:75,s:60,line:true,lc:'#2E1065'}]}"},
            {"Galaxy", "{a:'#0B1026',b:'#7C3AED',c:'#FFFFFF',style:'Galaxy',ps:120}"},
            {"Night", "{a:'#1E293B',b:'#000000',layers:[{k:'symbol',v:'Moon',col:'#FEF08A',x:50,y:55,s:60},{k:'symbol',v:'Star',col:'#FFFFFF',x:22,y:110,s:14,many:'Pair'},{k:'symbol',v:'Star',col:'#FFFFFF',x:50,y:128,s:18}]}"},
            {"Frost", "{a:'#DFF6FF',b:'#3B82F6',ew:10,es:'Glow',ec:'#FFFFFF',layers:[{k:'symbol',v:'Snowflake',col:'#FFFFFF',x:50,y:80,s:70}]}"},
            {"Marble", "{a:'#F5F7FA',b:'#C0C7D1',c:'#B8860B',style:'Marble',ew:4,ec:'#B8860B',shine:30}"},
            {"Dragon", "{a:'#22C55E',b:'#052E16',style:'Scales',layers:[{k:'symbol',v:'Eye',col:'#FACC15',x:50,y:70,s:60,line:true,lc:'#000000'}]}"},
            {"Hearts", "{a:'#EC4899',b:'#F9A8D4',layers:[{k:'symbol',v:'Heart',col:'#FFFFFF',x:50,y:80,s:18,many:'All over'}]}"},
            {"Champion", "{a:'#111418',b:'#374151',style:'Sunburst',ew:6,es:'Double',ec:'#FFAA00',layers:[{k:'symbol',v:'Trophy',col:'#FFAA00',x:50,y:65,s:60},{k:'text',v:'GG',col:'#FFFFFF',x:50,y:122,s:24}]}"},
            {"Duelist", "{a:'#7F1D1D',b:'#450A0A',style:'Slash',ew:8,es:'Stitches',ec:'#FCA5A5',layers:[{k:'symbol',v:'Swords',col:'#F5F7FA',x:50,y:80,s:70,line:true,lc:'#000000'}]}"},
            {"Vantage", "{a:'#1E293B',b:'#0B1220',style:'Hexagons',ew:5,ec:'#22C3E6',layers:[{k:'symbol',v:'Vantage',col:'#22C3E6',x:50,y:80,s:70}]}"},
            {"Inferno", "{a:'#1A0A0A',b:'#EF4444',c:'#FACC15',style:'Flames',ps:120,anim:{p:'Flow',spark:true,sec:30}}"},
            {"Portal", "{a:'#2E1065',b:'#A855F7',style:'Spiral',ps:130,soft:80,anim:{p:'Flow',sec:30},ew:5,es:'Glow',ec:'#E9D5FF'}"},
            {"Rainbow", "{a:'#EF4444',b:'#8B5CF6',style:'Fade',anim:{p:'Rainbow',shine:true,sec:50}}"},
            {"Neon", "{a:'#0B1220',b:'#0F172A',style:'Hexagons',ew:6,ec:'#22C3E6',anim:{edge:true,sec:30},layers:[{k:'symbol',v:'Vantage',col:'#22C3E6',x:50,y:80,s:70,mv:'Beat'}]}"}};

    private static List<JsonObject> designs;

    /** Everything a design decides, so picking one leaves nothing of the last. */
    private static final String[] LOOKS = {"a", "b", "c", "style", "ps", "pt", "soft", "layers", "art", "pal", "es", "ew", "ec", "folds", "dark", "cloth", "shine", "wings", "inside", "photo", "anim"};

    private static void from(MenuScreen s, Layout l) {
        if (designs == null) {
            designs = new ArrayList<>();
            for (String[] d : DESIGNS) {
                JsonObject o = args("name", d[0], "a", "#22C3E6", "b", "#1D4ED8", "c", "#FFFFFF", "style", "Fade", "ec", "#FFFFFF", "folds", 35, "dark", 25, "cloth", 30, "wings", "Same");
                for (var e : JsonParser.parseString(d[1]).getAsJsonObject().entrySet()) o.add(e.getKey(), e.getValue());
                CapeArt.modern(o);
                designs.add(o);
            }
        }
        l.add(new Widgets.Heading("Start from a design", null));
        List<Widget> cards = new ArrayList<>();
        for (JsonObject o : designs) cards.add(new MoreWidgets.LookCard(o, "capes", false, true, "Use this design", () -> {
            for (String k : LOOKS) cape().remove(k);
            StaffCreate.use(s, o.deepCopy());
            picked = 0;
        }));
        l.grid(4, cards);
        l.row(new Widgets.Button("Use my own picture", Theme.Icon.PLUS, true, () -> { StaffCreate.step(PICTURE); s.fresh(); }),
                new Widgets.Button("Surprise me", Theme.Icon.STAR, false, () -> surprise(s)));
        l.add(new Widgets.Button("Save this cape as a PNG file", Theme.Icon.PAGE, false, () -> export(s)));
    }

    /** Writes the cape to a file in the game's folder, laid out like the game's capes. */
    private static void export(MenuScreen s) {
        JsonObject c = cape().deepCopy();
        String name = str(c, "name").replaceAll("[^A-Za-z0-9 _-]", "").trim();
        java.nio.file.Path to = net.minecraft.client.Minecraft.getInstance().gameDirectory.toPath().resolve("vantage-capes").resolve((name.isEmpty() ? "cape" : name) + ".png");
        s.toast("Saving...");
        vantage.data.Io.run(() -> {
            String said = "Saved in your Minecraft folder: vantage-capes/" + to.getFileName();
            try {
                java.nio.file.Files.createDirectories(to.getParent());
                java.nio.file.Files.write(to, CapeArt.file(c));
            } catch (java.io.IOException e) {
                said = "Couldn't save it: " + e.getMessage();
            }
            String t = said;
            net.minecraft.client.Minecraft.getInstance().execute(() -> s.toast(t));
        });
    }

    // ------------------------------------------------------------------ your own picture

    private static volatile boolean reading;

    /** Puts a picture file on the cape that's open. */
    static void take(MenuScreen s, java.nio.file.Path file) {
        if (reading) return;
        reading = true;
        JsonObject on = cape();
        StaffCreate.step(PICTURE);
        s.fresh();
        vantage.data.Io.run(() -> {
            CapePictures.Taken got = null;
            String wrong = null;
            try {
                got = CapePictures.take(file);
            } catch (IllegalArgumentException e) {
                wrong = e.getMessage();
            } catch (Exception | OutOfMemoryError e) {
                vantage.Vantage.LOG.warn("Couldn't read a picture for a cape", e);
                wrong = "That picture can't be read.";
            }
            CapePictures.Taken g = got;
            String w = wrong;
            net.minecraft.client.Minecraft.getInstance().execute(() -> {
                reading = false;
                if (w != null) s.toast(w);
                else if (StaffCreate.isOpen() && (cape() == on || cape().equals(on))) put(g);
                s.requestRebuild();
            });
        });
    }

    private static void put(CapePictures.Taken g) {
        CapePictures.Pic p = g.pic();
        JsonObject o = args("id", p.id(), "n", g.frames(), "x", 50, "y", 80, "s", 100, "file", g.file(), "crisp", Math.max(p.w(), p.h() / g.frames()) <= 64);
        cape().add("photo", o);
        if (g.ms() > 0) anim().addProperty("sec", Math.max(5, Math.min(100, g.ms() / 100)));
        if (g.file()) for (String k : new String[]{"folds", "dark", "cloth"}) cape().addProperty(k, 0);   // a finished cape has its own
        MoreWidgets.Player.face(true);
    }

    private static void choose(MenuScreen s) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        try {
            vantage.compat.PickFile.picture(f -> mc.execute(() -> { if (StaffCreate.isOpen()) take(s, f); }), why -> mc.execute(() -> s.toast(why)));
        } catch (RuntimeException | LinkageError e) {
            vantage.Vantage.LOG.warn("No file window", e);
            s.toast("The file window can't open here. Drop the picture on the game instead.");
        }
    }

    private static final String[] TONES = {"As it is", "Grey", "My colours", "Old", "Neon"};

    private static void picture(MenuScreen s, Layout l) {
        if (!(cape().get("photo") instanceof JsonObject o)) {
            l.add(new CapeWidgets.Drop(() -> reading, () -> choose(s)));
            l.add(new Widgets.Note(() -> "Any picture works. A GIF makes an animated cape, and a finished Minecraft cape file goes on as it is, with its elytra. See-through parts show the pattern under it."));
            return;
        }
        boolean file = bool(o, "file");
        CapeArt.Photo now = CapeArt.photo(cape());
        Layout[] c = l.split(0.4f);
        c[0].add(new CapeWidgets.PlacePicture(208, CapeDesigner::cape));
        c[0].add(new Widgets.Note(() -> file ? "This is a finished cape, so it's already in place." : "Drag to move. Pull a corner or use the mouse wheel to change the size."));
        Layout r = c[1];
        r.row(new Widgets.Button("Change", Theme.Icon.PLUS, true, () -> choose(s)), new Widgets.Button("Take off", Theme.Icon.TRASH, false, () -> { cape().remove("photo"); s.requestRebuild(); }));
        if (file || Math.abs(now.ratio() - 2) < 0.01f) r.add(new Widgets.SwitchRow("It's a Minecraft cape file", "", () -> bool(o, "file"), () -> { o.addProperty("file", !file); s.requestRebuild(); }));
        if (!file) {
            r.row(new Widgets.Button("Fill the cape", Theme.Icon.CHECK, false, () -> fit(o, 100)),
                    new Widgets.Button("Show all of it", Theme.Icon.CHECK, false, () -> { float a = now.ratio(); fit(o, (int) Math.floor(100 * Math.min(16, 10 / a) / Math.max(16, 10 / a))); }));
            r.add(slider(o, "s", "Size", "", 100, 5, 400, 5, "%"));
            r.add(slider(o, "r", "Turn", "", 0, 0, 345, 15, "\u00b0"));
            r.add(onOff(s, o, "flip", "Mirror it"));
            r.add(onOff(s, o, "many", "Repeat it all over"));
        }
        r.add(onOff(s, o, "crisp", "Sharp pixels, for pixel art"));
        l.join(c);
        if (!file) {
            l.add(new Widgets.SwitchRow("Take out the background", "For a logo or a character on a plain colour", () -> num(o, "cut") > 0, () -> { o.addProperty("cut", num(o, "cut") > 0 ? 0 : 20); s.requestRebuild(); }));
            if (num(o, "cut") > 0) l.add(slider(o, "cut", "How much to take out", "Lower it if parts of your picture go missing", 20, 2, 100, 2, "%"));
        }
        l.add(new Widgets.Heading("Look", null));
        l.add(new Widgets.Chips(TONES, () -> Math.max(0, List.of(TONES).indexOf(str(o, "tone"))), i -> o.addProperty("tone", i == 0 ? "" : TONES[i])));
        l.add(slider(o, "light", "Brightness", "", 100, 0, 200, 5, "%"));
        l.add(slider(o, "vivid", "Colour", "0 is grey", 100, 0, 200, 5, "%"));
        l.add(slider(o, "see", "How strong", "Lower lets the pattern show through", 100, 10, 100, 5, "%"));
    }

    private static void fit(JsonObject o, int size) {
        o.addProperty("x", 50);
        o.addProperty("y", 80);
        o.addProperty("r", 0);
        o.addProperty("s", Math.max(5, size));
    }

    // ------------------------------------------------------------------ what moves

    private static JsonObject anim() {
        if (!(cape().get("anim") instanceof JsonObject)) cape().add("anim", new JsonObject());
        return cape().getAsJsonObject("anim");
    }

    private static final String[] PATTERN_MOVES = {"Nothing", "Pattern moves", "Colours swap", "Rainbow"}, MARK_MOVES = {"Stay still", "Up and down", "Spin", "Heartbeat", "Swing"},
            PHOTO_MOVES = {"Stay still", "Scroll", "Zoom in and out", "Swing"};

    /** Chips with friendly names for the words that are kept. */
    private static void moves(MenuScreen s, Layout l, JsonObject o, String k, String[] names, String[] kept) {
        l.add(new Widgets.Chips(names, () -> Math.max(0, List.of(kept).indexOf(str(o, k))), i -> { if (i == 0) o.remove(k); else o.addProperty(k, kept[i]); s.requestRebuild(); }));
    }

    private static void animation(MenuScreen s, Layout l) {
        JsonObject a = anim();
        l.add(new Widgets.Heading("Pattern and colours", null));
        moves(s, l, a, "p", PATTERN_MOVES, CapeArt.PATTERN_MOVES);
        if (str(a, "p").equals("Flow") && !CapeArt.FLOWS.contains(str(cape(), "style"))) l.add(new Widgets.Note(() -> "This pattern can't move. Pick another one, like Waves, Flames or Spiral."));
        if (str(a, "p").equals("Rainbow")) l.add(new Widgets.Note(() -> "Works best with strong colours. Black, white and grey stay as they are."));
        l.add(new Widgets.Heading("Light", null));
        l.add(onOff(s, a, "shine", "Shine that sweeps over it"));
        l.add(onOff(s, a, "spark", "Sparkles"));
        l.add(onOff(s, a, "edge", "Lights running around the edge"));
        if (cape().get("photo") instanceof JsonObject o && !bool(o, "file")) {
            l.add(new Widgets.Heading("Your picture", null));
            moves(s, l, o, "mv", PHOTO_MOVES, CapeArt.PHOTO_MOVES);
        }
        JsonArray all = layers();
        if (!all.isEmpty()) {
            l.add(new Widgets.Heading("Symbols and text", null));
            for (int i = 0; i < all.size(); i++) {
                JsonObject o = all.get(i).getAsJsonObject();
                if (all.size() > 1) l.add(new Widgets.Note(() -> str(o, "v")));
                moves(s, l, o, "mv", MARK_MOVES, CapeArt.MARK_MOVES);
            }
        }
        if (CapeArt.moves(cape())) {
            l.add(new Widgets.Heading("Speed", null));
            Supplier<Long> sec = () -> a.has("sec") ? num(a, "sec") : 40;
            l.add(new Widgets.NumberRow("One round takes", "Lower is faster", () -> Math.max(0, Math.min(1, (sec.get() - 5) / 95f)), () -> sec.get() / 10f + " s", v -> a.addProperty("sec", 5 + Math.round(v * 19) * 5), () -> {}));
        }
    }

    private static final Object[][] SETS = {{"Ocean", 0x22C3E6, 0x1D4ED8, 0xE0F7FF}, {"Sunset", 0xF97316, 0x9D174D, 0xFACC15}, {"Forest", 0x15803D, 0x052E16, 0xBEF264}, {"Galaxy", 0x8B5CF6, 0x0B1026, 0xF5D0FE},
            {"Fire", 0xEF4444, 0x450A0A, 0xFACC15}, {"Candy", 0xF9A8D4, 0xEC4899, 0xFFFFFF}, {"Gold", 0x111418, 0xFFAA00, 0xFEF08A}, {"Ice", 0xDFF6FF, 0x3B82F6, 0xFFFFFF},
            {"Ender", 0x0F766E, 0x111418, 0xD946EF}, {"Nether", 0x7F1D1D, 0x1A0A0A, 0xF97316}, {"Steel", 0x6B7280, 0x1E293B, 0xC0C7D1}, {"Mint", 0x86EFAC, 0x14B8A6, 0xF0FDF4}};

    private static void colours(MenuScreen s, Layout l) {
        l.add(new Widgets.Heading("Colours that go together", null));
        List<Widget> cards = new ArrayList<>();
        for (Object[] x : SETS) cards.add(new CapeWidgets.ColorSet((String) x[0], new int[]{(Integer) x[1], (Integer) x[2], (Integer) x[3]}, () -> {
            for (int i = 0; i < 3; i++) cape().addProperty(new String[]{"a", "b", "c"}[i], Widgets.hex((Integer) x[i + 1]));
        }));
        l.grid(4, cards);
        l.add(new Widgets.Heading("Or pick your own", null));
        l.add(colour(cape(), "a", "First colour"));
        l.add(colour(cape(), "b", "Second colour"));
        if (CapeArt.THREE.contains(str(cape(), "style"))) l.add(colour(cape(), "c", "Third colour"));
        l.add(StaffCreate.swap(s));
    }

    private static void pattern(MenuScreen s, Layout l) {
        String style = str(cape(), "style");
        List<String> all = List.of(CapeArt.STYLES);
        l.add(new Widgets.Heading("Pattern", style.isEmpty() ? "Plain" : style));
        l.add(new CapeWidgets.Pictures(CapeArt.STYLES, () -> CapeWidgets.patterns(cape()), CapeWidgets.PATTERN_W, CapeWidgets.PATTERN_H, 25, 40, () -> Math.max(0, all.indexOf(str(cape(), "style"))),
                i -> { cape().addProperty("style", CapeArt.STYLES[i]); s.requestRebuild(); }));
        if (style.equals("Plain")) return;
        l.add(new Widgets.Heading("Change it", null));
        if (CapeArt.SIZED.contains(style)) l.add(slider(cape(), "ps", "Size", "", 100, 25, 300, 5, "%"));
        l.add(slider(cape(), "pt", "Turn", "", 0, 0, 345, 15, "\u00b0"));
        l.add(slider(cape(), "soft", "How strong", "Lower lets the pattern fade into the first colour", 100, 10, 100, 5, "%"));
    }

    private static JsonArray layers() {
        if (!(cape().get("layers") instanceof JsonArray)) cape().add("layers", new JsonArray());
        return cape().getAsJsonArray("layers");
    }

    private static void add(MenuScreen s, JsonObject o) {
        if (layers().size() >= CapeArt.MOST) { s.toast("A cape can have " + CapeArt.MOST + " symbols and texts. Delete one first."); return; }
        layers().add(o);
        picked = layers().size() - 1;
        s.requestRebuild();
    }

    private static void symbols(MenuScreen s, Layout l) {
        JsonArray all = layers();
        picked = Math.max(0, Math.min(all.size() - 1, picked));
        JsonObject o = all.isEmpty() ? null : all.get(picked).getAsJsonObject();
        boolean words = str(o, "k").equals("text");
        l.row(new Widgets.Button("Add a symbol", Theme.Icon.PLUS, true, () -> add(s, args("k", "symbol", "v", "Star", "col", "#FFFFFF", "x", 50, "y", 80, "s", 50))),
                new Widgets.Button("Add text", Theme.Icon.TYPE, true, () -> { add(s, args("k", "text", "v", "NAME", "col", "#FFFFFF", "x", 50, "y", 80, "s", 40)); Widgets.TextBox.focused = "create.capes.words"; }));
        if (o == null) { l.add(new Widgets.Note(() -> "Add a symbol or your own text, then drag it on the cape to where you want it.")); return; }
        if (all.size() > 1) {
            String[] names = new String[all.size()];
            for (int i = 0; i < names.length; i++) { String v = str(all.get(i).getAsJsonObject(), "v"); names[i] = v.isBlank() ? "Text" : v.length() > 10 ? v.substring(0, 9) + "..." : v; }
            l.add(new Widgets.Chips(names, () -> picked, i -> { picked = i; Widgets.TextBox.focused = null; s.requestRebuild(); }));
        }
        l.gap(4);
        Layout[] c = l.split(0.4f);
        c[0].add(new CapeWidgets.Place(208, CapeDesigner::cape, () -> picked, i -> { picked = i; s.requestRebuild(); }));
        c[0].add(new Widgets.Note(() -> "Drag to move. Pull a corner or use the mouse wheel to change the size."));
        Layout r = c[1];
        if (words) {
            r.add(new Widgets.TextBox("create.capes.words", "Your text", () -> str(o, "v"), v -> o.addProperty("v", CapeArt.writable(v).toUpperCase(java.util.Locale.ROOT)), 16, Theme.Icon.TYPE));
            r.add(onOff(s, o, "down", "Letters under each other"));
        }
        r.add(slider(o, "s", "Size", words ? "Long text is kept small enough to fit" : "", 60, 10, 160, 2, ""));
        r.add(slider(o, "r", "Turn", "", 0, 0, 345, 15, "\u00b0"));
        r.add(slider(o, "see", "How strong", "", 100, 10, 100, 5, "%"));
        r.add(new Widgets.Chips(MANY, () -> Math.max(0, List.of(MANY).indexOf(str(o, "many"))), i -> { o.addProperty("many", MANY[i]); }));
        r.add(onOff(s, o, "line", "Outline"));
        if (!words) r.add(onOff(s, o, "flip", "Mirror it"));
        r.row(new Widgets.Button("Copy", Theme.Icon.PAGE, false, () -> { JsonObject n = o.deepCopy(); n.addProperty("y", Math.min(150, num(n, "y") + 20)); add(s, n); }),
                new Widgets.Button("Delete", Theme.Icon.TRASH, false, () -> { layers().remove(picked); s.requestRebuild(); }));
        if (all.size() > 1) r.add(new Widgets.Button(() -> "Move in front", Theme.Icon.UP, false, () -> picked < layers().size() - 1, () -> { layers().add(layers().remove(picked)); picked = layers().size() - 1; s.requestRebuild(); }));
        l.join(c);
        if (!words) {
            String[] names = CapeArt.symbols();
            l.add(new Widgets.Heading("Symbol", str(o, "v")));
            l.add(new CapeWidgets.Pictures(names, CapeWidgets::symbols, CapeWidgets.SYMBOL, CapeWidgets.SYMBOL, 22, 22, () -> List.of(names).indexOf(str(o, "v")), i -> { o.addProperty("v", names[i]); s.requestRebuild(); }));
        }
        l.add(colour(o, "col", "Colour"));
        if (bool(o, "line")) l.add(new MoreWidgets.ColorPick("Outline colour", () -> str(o, "lc").isEmpty() ? "#000000" : str(o, "lc"), v -> o.addProperty("lc", v), false));
    }

    private static final String[] MANY = {"One", "Pair", "All over"};

    private static void draw(MenuScreen s, Layout l) {
        Layout[] c = l.split(0.52f);
        c[0].add(new CapeWidgets.Draw(256, CapeDesigner::cape));
        Layout r = c[1];
        r.add(new Widgets.Heading("Tool", null));
        r.add(new Widgets.Chips(new String[]{"Paint", "Fill", "Rub out", "Take colour", "Line", "Box", "Circle"}, () -> CapeWidgets.Draw.tool.ordinal(), i -> { CapeWidgets.Draw.tool = CapeWidgets.Tool.values()[i]; s.requestRebuild(); }));
        if (CapeWidgets.Draw.tool == CapeWidgets.Tool.BOX || CapeWidgets.Draw.tool == CapeWidgets.Tool.CIRCLE) r.add(new Widgets.SwitchRow("Filled in", "", () -> CapeWidgets.Draw.filled, () -> CapeWidgets.Draw.filled = !CapeWidgets.Draw.filled));
        r.add(new Widgets.Heading("Brush", null));
        r.add(new Widgets.Chips(new String[]{"Small", "Medium", "Big"}, () -> CapeWidgets.Draw.brush - 1, i -> CapeWidgets.Draw.brush = i + 1));
        r.add(new Widgets.SwitchRow("Both sides at once", "", () -> CapeWidgets.Draw.mirror, () -> CapeWidgets.Draw.mirror = !CapeWidgets.Draw.mirror));
        r.add(new MoreWidgets.ColorPick("Colour", () -> Widgets.hex(CapeWidgets.Draw.color), v -> {
            CapeWidgets.Draw.color = Integer.parseInt(v.substring(1), 16);
            if (CapeWidgets.Draw.tool == CapeWidgets.Tool.ERASE || CapeWidgets.Draw.tool == CapeWidgets.Tool.PICK) CapeWidgets.Draw.tool = CapeWidgets.Tool.PAINT;
        }, false));
        r.add(new Widgets.Button("Clear my drawing", Theme.Icon.TRASH, false, () -> { cape().remove("art"); cape().remove("pal"); }));   // Undo brings it back
        r.add(new Widgets.Note(() -> "Drag on the cape to draw. Right click rubs out."));
        l.join(c);
    }

    private static void edge(MenuScreen s, Layout l) {
        chips(s, l, cape(), "es", "Edge", "Solid", "Double", "Dashes", "Stitches", "Glow");
        l.add(slider(cape(), "ew", "How thick", "0 is no edge", 0, 0, 30, 1, ""));
        l.add(colour(cape(), "ec", "Edge colour"));
    }

    private static void cloth(MenuScreen s, Layout l) {
        l.add(new Widgets.Heading("Cloth", null));
        l.add(slider(cape(), "folds", "Folds", "", 0, 0, 100, 5, "%"));
        l.add(slider(cape(), "cloth", "Fabric", "Fine threads, like real cloth", 0, 0, 100, 5, "%"));
        l.add(slider(cape(), "shine", "Shine", "", 0, 0, 100, 5, "%"));
        l.add(slider(cape(), "dark", "Darker at the bottom", "", 0, 0, 100, 5, "%"));
        l.add(new Widgets.Heading("Elytra", null));
        l.add(new Widgets.Chips(new String[]{"Same as the cape", "Only the two colours"}, () -> str(cape(), "wings").equals("Same") ? 0 : 1, i -> cape().addProperty("wings", i == 0 ? "Same" : "Fade")));
        l.add(new Widgets.Note(() -> "Text is left off the elytra, because the game mirrors one wing."));
        l.add(new Widgets.Heading("Inside of the cape", null));
        l.add(new Widgets.Chips(new String[]{"Same as the back", "Second colour"}, () -> str(cape(), "inside").equals("Plain") ? 1 : 0, i -> cape().addProperty("inside", i == 0 ? "Same" : "Plain")));
    }

    private static void surprise(MenuScreen s) {
        var r = ThreadLocalRandom.current();
        JsonObject c = cape();
        String[] marks = CapeArt.symbols();
        float hue = r.nextFloat();
        c.addProperty("a", MoreWidgets.color(hue, 0.55f + r.nextFloat() * 0.4f, 0.6f + r.nextFloat() * 0.4f));
        c.addProperty("b", MoreWidgets.color(hue + (r.nextBoolean() ? 0.08f : 0.5f), 0.6f, 0.2f + r.nextFloat() * 0.5f));
        c.addProperty("c", MoreWidgets.color(hue + 0.3f, 0.35f, 0.95f));
        c.addProperty("style", CapeArt.STYLES[r.nextInt(CapeArt.STYLES.length)]);
        c.addProperty("ps", 70 + r.nextInt(9) * 10);
        c.addProperty("pt", r.nextInt(3) == 0 ? 15 * r.nextInt(24) : 0);
        String gold = r.nextInt(3) == 0 ? "#FFAA00" : "#FFFFFF";
        JsonArray l = new JsonArray();
        if (r.nextInt(4) > 0) l.add(args("k", "symbol", "v", marks[r.nextInt(marks.length - 6)], "col", gold, "x", 50, "y", 60 + r.nextInt(30), "s", 45 + r.nextInt(35), "line", r.nextBoolean(), "lc", "#000000"));
        c.add("layers", l);
        c.remove("art");
        c.remove("pal");
        c.remove("photo");
        c.remove("anim");
        if (r.nextInt(3) == 0) {
            JsonObject a = args("sec", 30 + r.nextInt(5) * 10);
            a.addProperty(new String[]{"shine", "spark", "edge"}[r.nextInt(3)], true);
            if (r.nextBoolean()) a.addProperty("p", "Flow");
            c.add("anim", a);
        }
        c.addProperty("es", new String[]{"Solid", "Double", "Dashes", "Stitches", "Glow"}[r.nextInt(5)]);
        c.addProperty("ew", r.nextInt(3) == 0 ? 0 : 4 + r.nextInt(6));
        c.addProperty("ec", gold);
        c.addProperty("shine", r.nextInt(3) * 20);
        picked = 0;
        s.requestRebuild();
    }
}
