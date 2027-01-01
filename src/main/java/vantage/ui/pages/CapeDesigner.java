package vantage.ui.pages;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import vantage.badge.CapeArt;
import vantage.badge.CapeEffects;
import vantage.badge.CapePictures;
import vantage.badge.Capes;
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

    static final String[] STEPS = {"Start from", "Picture", "Colours", "Pattern", "Layers", "Draw", "Edge", "Animation", "Timeline", "Cloth and wings", "Who and when"};
    private static final int PICTURE = 1, LAYERS = 4, TIMELINE = 8;

    private static int picked;   // which symbol or words are being changed

    /** A cape was opened, or a new one started. */
    static void start(JsonObject c, boolean fresh) {
        if (fresh) for (Object[] o : new Object[][]{{"a", "#22C3E6"}, {"b", "#1D4ED8"}, {"c", "#FFFFFF"}, {"style", "Fade"}, {"ec", "#FFFFFF"}, {"folds", 35}, {"dark", 25}, {"cloth", 30}, {"wings", "Same"}})
            if (o[1] instanceof Integer n) c.addProperty((String) o[0], n); else c.addProperty((String) o[0], (String) o[1]);
        for (String[] k : new String[][]{{"a", "#22C3E6"}, {"b", "#1E293B"}, {"c", "#FFFFFF"}, {"ec", "#FFFFFF"}, {"style", "Plain"}}) if (str(c, k[0]).isEmpty()) c.addProperty(k[0], k[1]);
        CapeArt.modern(c);
        for (String k : new String[]{"anim", "adj"}) if (!(c.get(k) instanceof JsonObject)) c.add(k, new JsonObject());
        picked = tab = 0;
        history.clear();
        history.add(c.toString());
        at = 0;
    }

    private static JsonObject cape() { return StaffCreate.draft(); }

    static void part(MenuScreen s, Layout l, int step) {
        l.card(null, null);
        if (step != TIMELINE) Capes.held = step == LAYERS ? first(chosen()) : -1;
        switch (step) {
            case 0 -> from(s, l);
            case PICTURE -> picture(s, l);
            case 2 -> colours(s, l);
            case 3 -> pattern(s, l);
            case 4 -> symbols(s, l);
            case 5 -> draw(s, l);
            case 6 -> edge(s, l);
            case 7 -> animation(s, l);
            case TIMELINE -> timeline(s, l);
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
    static Widget slider(JsonObject o, String k, String name, String what, int def, int least, int most, int step, String unit) {
        Supplier<Long> now = () -> o.has(k) ? num(o, k) : def;
        return slide(name, what, now, v -> o.addProperty(k, v), least, most, step, unit);
    }

    /** A slider with a - and a + for one step. */
    private static Widget slide(String name, String what, Supplier<Long> now, java.util.function.LongConsumer set, int least, int most, int step, String unit) {
        return new Widgets.NumberRow(name, what, () -> Math.max(0, Math.min(1, (now.get() - least) / (float) (most - least))), () -> now.get() + unit,
                v -> set.accept(least + Math.round(v * (most - least) / step) * step), () -> {}).nudge(by -> set.accept(Math.max(least, Math.min(most, now.get() + (long) by * step))));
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
            {"Neon", "{a:'#0B1220',b:'#0F172A',style:'Hexagons',ew:6,ec:'#22C3E6',anim:{edge:true,sec:30},layers:[{k:'symbol',v:'Vantage',col:'#22C3E6',x:50,y:80,s:70,mv:'Beat'}]}"},
            {"Blizzard", "{a:'#DFF6FF',b:'#1E3A8A',style:'Fade',ew:6,es:'Dots',ec:'#FFFFFF',anim:{fx:[{k:'Snow',col:'#FFFFFF',n:140}],sec:60},layers:[{k:'symbol',v:'Snowflake',col:'#FFFFFF',col2:'#7DD3FC',gr:true,x:50,y:70,s:60,mv:'Spin',fx:'Glow',fc:'#7DD3FC'}]}"},
            {"Storm", "{a:'#1E293B',b:'#0B1020',style:'Marble',c:'#334155',anim:{fx:[{k:'Lightning',col:'#CDE7FF'},{k:'Rain',col:'#A5D8FF',s:80}],sec:40}}"},
            {"Northern lights", "{a:'#020617',b:'#0F172A',style:'Fade',anim:{fx:[{k:'Aurora',col:'#4ADE80',n:130},{k:'Shooting stars',col:'#FFFFFF'}],sec:80}}"},
            {"Campfire", "{a:'#1C0A00',b:'#7C2D12',style:'Fade',ew:5,es:'Zigzag',ec:'#F97316',anim:{fx:[{k:'Embers',col:'#FF9A3C',n:150},{k:'Smoke',col:'#57534E',n:60}],sec:50}}"},
            {"Hologram", "{a:'#042F2E',b:'#0B1220',style:'Hexagons',ew:4,es:'Corners',ec:'#7DF9FF',anim:{fx:[{k:'Scan line',col:'#7DF9FF'},{k:'Glitch'}],sec:40},layers:[{k:'symbol',v:'Vantage',col:'#7DF9FF',x:50,y:75,s:65,fx:'Glow',fc:'#22D3EE',mv:'Flash'}]}"},
            {"Victory", "{a:'#312E81',b:'#111827',style:'Sunburst',ew:5,es:'Scallops',ec:'#FFAA00',anim:{fx:[{k:'Confetti'}],sec:50},layers:[{k:'symbol',v:'Trophy',col:'#FEF08A',col2:'#F59E0B',gr:true,x:50,y:70,s:60,fx:'Shadow',mv:'Bounce'},{k:'text',v:'GG',col:'#FFFFFF',x:50,y:122,s:24,mv:'Rainbow'}]}"}};

    private static List<JsonObject> designs;

    /** Everything a design decides, so picking one leaves nothing of the last. */
    private static final String[] LOOKS = {"a", "b", "c", "style", "ps", "pt", "soft", "layers", "art", "pal", "es", "ew", "ec", "folds", "dark", "cloth", "shine", "wings", "inside", "photo", "anim", "adj", "hd", "hpal"};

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
            for (String k : new String[]{"anim", "adj"}) obj(k);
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
        JsonObject o = args("id", p.id(), "n", g.frames(), "x", 50, "y", 80, "s", 100, "file", g.file(), "crisp", Math.max(p.w(), p.h() / g.frames()) <= 64, "shp", 120);   // a little sharper: it's seen on cloth, from a few blocks away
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
            l.add(new CapeWidgets.Drop("PNG, JPG or GIF", () -> reading, () -> choose(s)));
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
        if (file || Math.abs(now.ratio() - 2) < 0.05f) r.add(new Widgets.SwitchRow("It's a Minecraft cape file", "", () -> bool(o, "file"), () -> { o.addProperty("file", !file); s.requestRebuild(); }));
        if (!file) {
            r.row(new Widgets.Button("Fill the cape", Theme.Icon.CHECK, false, () -> fit(o, 100)),
                    new Widgets.Button("Show all of it", Theme.Icon.CHECK, false, () -> { float a = now.ratio(); fit(o, (int) Math.floor(100 * Math.min(16, 10 / a) / Math.max(16, 10 / a))); }));
            r.add(slider(o, "s", "Size", "", 100, 5, 400, 5, "%"));
            r.add(slider(o, "wide", "Stretch sideways", "", 100, 25, 400, 5, "%"));
            r.add(slider(o, "r", "Turn", "", 0, 0, 359, 1, "\u00b0"));
            r.add(onOff(s, o, "flip", "Mirror it"));
            r.add(onOff(s, o, "many", "Repeat it all over"));
        }
        r.add(onOff(s, o, "crisp", "Sharp pixels, for pixel art"));
        l.join(c);
        l.card(null, null);
        if (!file) {
            l.add(new Widgets.SwitchRow("Take out the background", "For a logo or a character on a plain colour", () -> num(o, "cut") > 0, () -> { o.addProperty("cut", num(o, "cut") > 0 ? 0 : 20); s.requestRebuild(); }));
            if (num(o, "cut") > 0) l.add(slider(o, "cut", "How much to take out", "Lower it if parts of your picture go missing", 20, 2, 100, 2, "%"));
        }
        l.add(new Widgets.Heading("Look", null));
        l.add(new Widgets.Chips(TONES, () -> Math.max(0, List.of(TONES).indexOf(str(o, "tone"))), i -> o.addProperty("tone", i == 0 ? "" : TONES[i])));
        l.grid(2, List.of(slider(o, "light", "Brightness", "", 100, 0, 200, 5, "%"), slider(o, "con", "Contrast", "", 100, 0, 200, 5, "%"),
                slider(o, "vivid", "Colour", "0 is grey", 100, 0, 200, 5, "%"), slider(o, "hue", "Change the colours", "", 0, 0, 355, 5, "\u00b0")));
        if (!bool(o, "crisp")) l.add(slider(o, "shp", "Sharpness", "Under 100 makes it blurry", 100, 0, 200, 5, "%"));
        l.add(slider(o, "see", "How strong", "Lower lets the pattern show through", 100, 10, 100, 5, "%"));
        l.add(slider(o, "fade", "Fade out at the edges", "Shows the pattern around it", 0, 0, 100, 5, "%"));
    }

    private static void fit(JsonObject o, int size) {
        o.addProperty("x", 50);
        o.addProperty("y", 80);
        o.addProperty("r", 0);
        o.addProperty("s", Math.max(5, size));
    }

    // ------------------------------------------------------------------ what moves

    /** One of the cape's groups of numbers, made when it isn't there. */
    private static JsonObject obj(String k) {
        if (!(cape().get(k) instanceof JsonObject)) cape().add(k, new JsonObject());
        return cape().getAsJsonObject(k);
    }

    private static JsonObject anim() { return obj("anim"); }

    private static final String[] PATTERN_MOVES = {"Nothing", "Move forwards", "Colours swap", "Rainbow", "Move backwards", "Turn", "Zoom in and out", "Wobble", "Drift", "Three colours", "Bright and dark"},
            MARK_MOVES = {"Stay still", "Up and down", "Spin", "Heartbeat", "Swing", "Side to side", "Circle", "Turn over", "Shake", "Bounce", "Grow and shrink", "Squash", "Blink", "Fade", "Rainbow", "Flash", "Fall", "Rise", "Fly past", "Write itself"},
            PHOTO_MOVES = {"Stay still", "Scroll", "Zoom in and out", "Swing", "Side to side", "Up and down", "Spin", "Shake", "Fade", "Flash", "Scroll sideways", "Scroll down", "Circle", "Bounce", "Heartbeat", "Turn over", "Under water", "Swirl", "Glitch", "Rainbow"};

    /** Chips with friendly names for the words that are kept. */
    private static void moves(MenuScreen s, Layout l, JsonObject o, String k, String[] names, String[] kept) {
        l.add(new Widgets.Chips(names, () -> Math.max(0, List.of(kept).indexOf(str(o, k))), i -> { if (i == 0) o.remove(k); else o.addProperty(k, kept[i]); s.requestRebuild(); }));
    }

    /** What something does, a second thing at the same time, and how. */
    private static void motion(MenuScreen s, Layout l, JsonObject o, String[] names, String[] kept) {
        moves(s, l, o, "mv", names, kept);
        if (str(o, "mv").isEmpty() && str(o, "mv2").isEmpty()) return;
        l.add(new Widgets.Heading("At the same time", null));
        moves(s, l, o, "mv2", names, kept);
        l.grid(2, List.of(slider(o, "ms", "How often", "", 1, 1, 4, 1, "x"),
                slider(o, "ma", "How much", "", 100, 10, 300, 10, "%")));
        l.add(slider(o, "mo", "Starts later", "So things don't all move together", 0, 0, 95, 5, "%"));
    }

    /** Picking effects and changing them. a: where they're kept. what: what they're on. size: how big a new one is. */
    static void effects(MenuScreen s, Layout l, JsonObject a, String what, int size) {
        if (!(a.get("fx") instanceof JsonArray)) a.add("fx", new JsonArray());
        JsonArray on = a.getAsJsonArray("fx");
        String[] names = CapeEffects.KINDS.stream().map(CapeEffects.Kind::name).toArray(String[]::new);
        java.util.function.IntUnaryOperator where = i -> { for (int j = 0; j < on.size(); j++) if (str(on.get(j).getAsJsonObject(), "k").equals(names[i])) return j; return -1; };
        l.add(new Widgets.Heading("Effects over the " + what, on.size() + " of " + CapeEffects.MOST));
        l.add(new CapeWidgets.Pictures(CapeEffects.KINDS.stream().map(CapeEffects.Kind::label).toArray(String[]::new), CapeWidgets::effects, CapeWidgets.PATTERN_W, CapeWidgets.PATTERN_H, 25, 40, i -> where.applyAsInt(i) >= 0, i -> {
            int at = where.applyAsInt(i);
            if (at >= 0) on.remove(at);
            else if (on.size() >= CapeEffects.MOST) { s.toast("You can use " + CapeEffects.MOST + " effects at once. Click one that's on to take it off."); return; }
            else {
                JsonObject o = args("k", names[i], "col", Widgets.hex(CapeEffects.KINDS.get(i).color()));
                if (size != 100) o.addProperty("s", size);
                on.add(o);
            }
            s.requestRebuild();
        }));
        for (int i = 0; i < on.size(); i++) {
            JsonObject o = on.get(i).getAsJsonObject();
            String k = str(o, "k");
            l.add(new Widgets.Heading(CapeEffects.label(k), null));
            if (!CapeEffects.colourless(k)) l.add(colour(o, "col", "Colour"));
            l.grid(2, List.of(slider(o, "n", "How much", "", 100, 10, 300, 10, "%"),
                    slider(o, "s", "Size", "", 100, 25, 300, 5, "%")));
            l.grid(2, List.of(slider(o, "see", "How strong", "", 100, 10, 100, 5, "%"), slider(o, "sp", "How often", "", 1, 1, 4, 1, "x")));
            Widget later = slider(o, "o", "Starts later", "", 0, 0, 95, 5, "%");
            if (CapeEffects.windy(k)) l.grid(2, List.of(later, slider(o, "w", "Wind", "Left or right", 0, -100, 100, 10, "")));
            else l.add(later);
            l.add(new Widgets.Chips(CapeEffects.PLACES, () -> Math.max(0, List.of(CapeEffects.PLACES).indexOf(str(o, "at"))), at -> { if (at == 0) o.remove("at"); else o.addProperty("at", CapeEffects.PLACES[at]); s.requestRebuild(); }));
        }
    }

    private static void animation(MenuScreen s, Layout l) {
        JsonObject a = anim();
        effects(s, l, a, "cape", 100);
        l.add(new Widgets.Heading("Pattern and colours", null));
        moves(s, l, a, "p", PATTERN_MOVES, CapeArt.PATTERN_MOVES);
        String p = str(a, "p");
        if ((p.equals("Flow") || p.equals("Back")) && !CapeArt.FLOWS.contains(str(cape(), "style"))) l.add(new Widgets.Note(() -> "This pattern can't do that. Pick another one, like Waves, Flames or Spiral."));
        if (p.equals("Rainbow")) l.add(new Widgets.Note(() -> "Works best with strong colours. Black, white and grey stay as they are."));
        if (p.equals("Three")) l.add(colour(cape(), "c", "Third colour"));
        if (!p.isEmpty()) l.add(slider(a, "ps", "How often", "", 1, 1, 4, 1, "x"));
        if (cape().get("photo") instanceof JsonObject o && !bool(o, "file")) {
            l.add(new Widgets.Heading("Your picture", null));
            motion(s, l, o, PHOTO_MOVES, CapeArt.PHOTO_MOVES);
            if (num(o, "n") > 1) l.add(onOff(s, o, "back", "Play it backwards"));
        }
        JsonArray all = layers();
        if (!all.isEmpty()) {
            picked = Math.max(0, Math.min(all.size() - 1, picked));
            l.add(new Widgets.Heading("Symbols and text", null));
            if (all.size() > 1) l.add(new Widgets.Chips(names(), () -> picked, i -> { picked = i; s.requestRebuild(); }));
            motion(s, l, all.get(picked).getAsJsonObject(), MARK_MOVES, CapeArt.MARK_MOVES);
            l.add(new Widgets.Button("Move it your own way on the timeline", Theme.Icon.PLAY, false, () -> { StaffCreate.step(TIMELINE); s.fresh(); }));
        }
        if (CapeArt.moves(cape())) {
            l.add(new Widgets.Heading("Speed", null));
            speed(l);
        }
    }

    private static void speed(Layout l) {
        JsonObject a = anim();
        round(l, a);
        l.add(new Widgets.SwitchRow("Extra smooth", "More pictures a second, each a little less sharp", () -> bool(a, "fluid"), () -> a.addProperty("fluid", !bool(a, "fluid"))));
    }

    static void round(Layout l, JsonObject a) {
        Supplier<Long> sec = () -> a.has("sec") ? num(a, "sec") : 40;
        l.add(new Widgets.NumberRow("One round takes", "Lower is faster", () -> Math.max(0, Math.min(1, (sec.get() - 5) / 195f)), () -> sec.get() / 10f + " s", v -> a.addProperty("sec", 5 + Math.round(v * 39) * 5), () -> {})
                .nudge(by -> a.addProperty("sec", Math.max(5, Math.min(200, sec.get() + by)))));
    }

    // ------------------------------------------------------------------ the timeline

    /** Something that can be animated is on the cape, and one of them is picked. */
    private static JsonObject chosen() {
        JsonArray all = layers();
        picked = Math.max(0, Math.min(all.size() - 1, picked));
        return all.isEmpty() ? null : all.get(picked).getAsJsonObject();
    }

    /** When its first key is, or -1 without keys. The Layers part stops there, so a change goes in that key. */
    private static float first(JsonObject o) {
        long t = 100;
        if (o != null && o.get("keys") instanceof JsonArray keys) for (var e : keys) t = Math.min(t, num(e.getAsJsonObject(), "t"));
        return t == 100 ? -1 : t / 100f;
    }

    /** What the picked one's box is moved in: nothing while it's locked. */
    private static JsonObject spot() {
        JsonObject o = chosen();
        return o == null || bool(o, "lock") ? null : spot(o);
    }

    /** Where a change of its place, size, turn or strength goes: in itself, or in the key at this moment when it has keys. */
    private static JsonObject spot(JsonObject o) {
        if (!(o.get("keys") instanceof JsonArray keys) || keys.isEmpty()) return o;
        if (Capes.held < 0) Capes.held = Capes.moment(cape());
        JsonObject near = near(o, keys.size() >= CapeArt.MOST_KEYS ? 100 : 1);
        if (near == null) keys.add(near = key(o));
        else Capes.held = num(near, "t") / 100f;
        return near;
    }

    /** The key at this moment, or at most this far from it. */
    private static JsonObject near(JsonObject o, int far) {
        JsonObject best = null;
        long at = Math.round(Math.max(0, Capes.held) * 100), dist = far + 1;
        if (o.get("keys") instanceof JsonArray keys) for (var e : keys) {
            long d = Math.abs(num(e.getAsJsonObject(), "t") - at);
            if (d < dist) { dist = d; best = e.getAsJsonObject(); }
        }
        return best;
    }

    /** A key that has it the way it is at this moment. */
    private static JsonObject key(JsonObject o) {
        CapeArt.Sticker k = CapeArt.sticker(o).at(Math.max(0, Capes.held));
        return args("t", Math.min(99, Math.round(Math.max(0, Capes.held) * 100)), "x", Math.round(k.x() * 10), "y", Math.round(k.y() * 10), "s", Math.round(k.size() * 10), "r", k.turn(), "see", Math.round(k.strength() * 100));
    }

    /** A slider for something a key can change. */
    private static Widget placed(JsonObject o, String k, String name, int least, int most, int step, String unit) {
        return slide(name, "", () -> {
            CapeArt.Sticker x = CapeArt.sticker(o).at(Capes.moment(cape()));
            return (long) Math.round(switch (k) { case "x" -> x.x() * 10; case "y" -> x.y() * 10; case "s" -> x.size() * 10; case "r" -> x.turn(); default -> x.strength() * 100; });
        }, v -> spot(o).addProperty(k, v), least, most, step, unit);
    }

    /** Ready keys: t, x, y, s (% of its size), r, see. */
    private static final Object[][] READY = {
            {"Slide across", new int[][]{{0, -25, 80, 100, 0, 100}, {30, 50, 80, 100, 0, 100}, {65, 50, 80, 100, 0, 100}, {99, 125, 80, 100, 0, 100}}},
            {"Drop in", new int[][]{{0, 50, -30, 100, 0, 100}, {25, 50, 80, 100, 0, 100}, {80, 50, 80, 100, 0, 100}, {99, 50, 190, 100, 0, 100}}},
            {"Pop in", new int[][]{{0, 50, 80, 10, 0, 0}, {20, 50, 80, 130, 0, 100}, {28, 50, 80, 100, 0, 100}, {80, 50, 80, 100, 0, 100}, {99, 50, 80, 10, 0, 0}}},
            {"Around the cape", new int[][]{{0, 25, 30, 60, 0, 100}, {25, 75, 30, 60, 90, 100}, {50, 75, 130, 60, 180, 100}, {75, 25, 130, 60, 270, 100}}},
            {"Zoom to you", new int[][]{{0, 50, 80, 30, 0, 60}, {50, 50, 80, 160, 0, 100}, {80, 50, 80, 160, 0, 100}}}};

    private static void ready(JsonObject o, int[][] keys) {
        long size = Math.max(5, num(o, "s") == 0 ? 60 : num(o, "s"));
        JsonArray out = new JsonArray();
        for (int[] k : keys) out.add(args("t", k[0], "x", k[1], "y", k[2], "s", Math.max(5, size * k[3] / 100), "r", k[4], "see", k[5]));
        o.add("keys", out);
        Capes.held = -1;
    }

    private static void timeline(MenuScreen s, Layout l) {
        JsonObject o = chosen();
        if (o == null) { adding(s, l); l.add(new Widgets.Note(() -> "Add a symbol or text first. Here you then set where it is at each moment, and the cape moves it from one to the next.")); return; }
        Layout[] c = l.split(0.4f);
        c[0].add(new CapeWidgets.Place(208, CapeDesigner::cape, () -> picked, i -> { picked = i; s.requestRebuild(); }, CapeDesigner::spot));
        Layout r = c[1];
        r.row(new Widgets.Button(() -> Capes.held < 0 ? "Stop here" : "Play", Capes.held < 0 ? Theme.Icon.PAUSE : Theme.Icon.PLAY, true, () -> true, () -> { Capes.held = Capes.held < 0 ? Capes.moment(cape()) : -1; s.requestRebuild(); }),
                new Widgets.Button("To the start", Theme.Icon.LEFT, false, () -> { Capes.held = 0; s.requestRebuild(); }));
        r.row(new Widgets.Button("Add key", Theme.Icon.PLUS, false, () -> {
            if (Capes.held < 0) Capes.held = o.has("keys") ? Capes.moment(cape()) : 0;
            JsonArray keys = o.get("keys") instanceof JsonArray k ? k : new JsonArray();
            if (near(o, 1) != null) { s.toast("There's a key here already. Move the line first."); return; }
            if (keys.size() >= CapeArt.MOST_KEYS) { s.toast("One line can have " + CapeArt.MOST_KEYS + " keys."); return; }
            keys.add(key(o));
            o.add("keys", keys);
            s.requestRebuild();
        }), new Widgets.Button(() -> "Delete key", Theme.Icon.TRASH, false, () -> Capes.held >= 0 && near(o, 1) != null, () -> {
            o.getAsJsonArray("keys").remove(near(o, 1));
            if (o.getAsJsonArray("keys").isEmpty()) o.remove("keys");
            s.requestRebuild();
        }));
        r.add(placed(o, "s", "Size", 5, 300, 1, ""));
        r.add(placed(o, "r", "Turn", 0, 359, 1, "\u00b0"));
        r.add(placed(o, "see", "How strong", 0, 100, 5, "%"));
        r.add(new Widgets.Heading("Between the keys", null));
        r.add(new Widgets.Chips(new String[]{"Smooth", "Even", "Bouncy", "Jump"}, () -> Math.max(0, List.of(CapeArt.EASES).indexOf(str(o, "ease"))), i -> o.addProperty("ease", CapeArt.EASES[i])));
        l.join(c);
        l.card(null, null);
        l.add(new CapeWidgets.Timeline(CapeDesigner::cape, layers().size(), () -> picked, i -> { picked = i; s.requestRebuild(); }));
        l.add(new Widgets.Note(() -> "Add a key, move the line, then drag it on the cape: that makes the next key. Right click a key to delete it."));
        speed(l);
        l.add(new Widgets.Heading("Ready made", null));
        String[] names = new String[READY.length];
        for (int i = 0; i < names.length; i++) names[i] = (String) READY[i][0];
        l.add(new Widgets.Chips(names, () -> -1, i -> { ready(o, (int[][]) READY[i][1]); s.requestRebuild(); }));
        if (o.has("keys")) l.add(new Widgets.Button("Take all its keys away", Theme.Icon.TRASH, false, () -> { o.remove("keys"); s.requestRebuild(); }));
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
        JsonObject a = obj("adj");
        l.add(new Widgets.Heading("Adjust the whole cape", null));
        l.grid(2, List.of(slider(a, "light", "Brightness", "", 100, 0, 200, 5, "%"),
                slider(a, "contrast", "Contrast", "", 100, 0, 200, 5, "%"),
                slider(a, "vivid", "Colour", "0 is grey", 100, 0, 200, 5, "%"),
                slider(a, "hue", "Shift the colours", "", 0, 0, 355, 5, "\u00b0")));
        l.add(new Widgets.Button("Back to normal", Theme.Icon.RESET, false, () -> { for (String k : new String[]{"light", "contrast", "vivid", "hue"}) a.remove(k); }));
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
        l.add(slider(cape(), "pt", "Turn", "", 0, 0, 359, 1, "\u00b0"));
        l.grid(2, List.of(slider(obj("adj"), "x", "Move sideways", "", 0, -100, 100, 1, ""),
                slider(obj("adj"), "y", "Move up or down", "", 0, -160, 160, 1, "")));
        l.add(slider(cape(), "soft", "How strong", "Lower lets the pattern fade into the first colour", 100, 10, 100, 5, "%"));
    }

    private static JsonArray layers() {
        if (!(cape().get("layers") instanceof JsonArray)) cape().add("layers", new JsonArray());
        return cape().getAsJsonArray("layers");
    }

    private static void add(MenuScreen s, JsonObject o) {
        if (layers().size() >= CapeArt.MOST) { s.toast("You can use " + CapeArt.MOST + " symbols and texts. Delete one first."); return; }
        layers().add(o);
        picked = layers().size() - 1;
        s.requestRebuild();
    }

    private static String[] names() {
        String[] names = new String[layers().size()];
        for (int i = 0; i < names.length; i++) { String v = CapeWidgets.Layers.name(layers().get(i).getAsJsonObject()); names[i] = v.length() > 10 ? v.substring(0, 9) + "..." : v; }
        return names;
    }

    private static void adding(MenuScreen s, Layout l) {
        l.row(new Widgets.Button("Add a symbol", Theme.Icon.PLUS, true, () -> { tab = 0; add(s, args("k", "symbol", "v", "Star", "col", "#FFFFFF", "x", 50, "y", 80, "s", 50)); }),
                new Widgets.Button("Add text", Theme.Icon.TYPE, true, () -> { tab = 0; add(s, args("k", "text", "v", "NAME", "col", "#FFFFFF", "x", 50, "y", 80, "s", 40)); Widgets.TextBox.focused = "create.capes.words"; }));
    }

    private static int tab;   // which part of a layer is being changed

    private static final String[] BLENDS = {"Normal", "Darken", "Lighten", "Contrast", "Glow"};

    private static void symbols(MenuScreen s, Layout l) {
        adding(s, l);
        JsonObject o = chosen();
        if (o == null) { l.add(new Widgets.Note(() -> "Add a symbol or your own text, then drag it on the cape to where you want it.")); return; }
        boolean words = str(o, "k").equals("text");
        l.gap(4);
        Layout[] c = l.split(0.4f);
        c[0].add(new CapeWidgets.Place(208, CapeDesigner::cape, () -> picked, i -> { picked = i; s.requestRebuild(); }, CapeDesigner::spot));
        c[0].add(new Widgets.Note(() -> "Drag to move, or use the arrow keys. Pull a corner or use the mouse wheel to change the size."));
        if (first(o) >= 0) c[0].add(new Widgets.Note(() -> "This one moves on the timeline. Here you change its first key."));
        Layout r = c[1];
        r.add(new Widgets.Heading("Layers", layers().size() + " of " + CapeArt.MOST));
        r.add(new CapeWidgets.Layers(layers(), () -> picked, i -> { picked = i; Widgets.TextBox.focused = null; }, s::requestRebuild));
        r.row(new Widgets.Button("Copy", Theme.Icon.PAGE, false, () -> { JsonObject n = o.deepCopy(); n.remove("lock"); if (!n.has("keys")) n.addProperty("y", Math.min(150, num(n, "y") + 20)); add(s, n); }),
                new Widgets.Button("Delete", Theme.Icon.TRASH, false, () -> { layers().remove(picked); s.requestRebuild(); }));
        r.gap(2);
        r.add(new Widgets.Chips(new String[]{words ? "Text" : "Symbol", "Place", "Colour", "Shadow"}, () -> tab, i -> { tab = i; Widgets.TextBox.focused = null; s.requestRebuild(); }));
        if (tab == 0 && words) {
            r.add(new Widgets.TextBox("create.capes.words", "Your text", () -> str(o, "v"), v -> o.addProperty("v", CapeArt.writable(v).toUpperCase(java.util.Locale.ROOT)), 16, Theme.Icon.TYPE));
            r.add(onOff(s, o, "down", "Letters under each other"));
        }
        if (tab < 2) r.add(placed(o, "s", "Size", 5, 300, 1, ""));
        if (tab == 0) r.add(new Widgets.Chips(MANY, () -> Math.max(0, List.of(MANY).indexOf(str(o, "many"))), i -> o.addProperty("many", MANY[i])));
        if (tab == 1) {
            r.add(placed(o, "x", "Across", -60, 160, 1, ""));
            r.add(placed(o, "y", "Down", -60, 220, 1, ""));
            r.row(new Widgets.Button("Centre across", Theme.Icon.SWAP, false, () -> spot(o).addProperty("x", 50)), new Widgets.Button("Centre down", Theme.Icon.SORT, false, () -> spot(o).addProperty("y", 80)));
            r.add(placed(o, "r", "Turn", 0, 359, 1, "\u00b0"));
            r.add(slider(o, "wd", "Stretch", "", 100, 20, 400, 5, "%"));
            r.add(onOff(s, o, "flip", "Mirror it"));
        }
        if (tab == 2) {
            r.add(placed(o, "see", "How strong", 0, 100, 5, "%"));
            r.add(new Widgets.Heading("How it goes on the cape", null));
            r.add(new Widgets.Chips(BLENDS, () -> Math.max(0, List.of(CapeArt.BLENDS).indexOf(str(o, "bl"))), i -> o.addProperty("bl", CapeArt.BLENDS[i])));
        }
        l.join(c);
        if (tab != 1) l.card(null, null);
        if (tab == 0 && !words) {
            String[] names = CapeArt.symbols();
            l.add(new Widgets.Heading("Symbol", str(o, "v")));
            l.add(new CapeWidgets.Pictures(names, CapeWidgets::symbols, CapeWidgets.SYMBOL, CapeWidgets.SYMBOL, 22, 22, () -> List.of(names).indexOf(str(o, "v")), i -> { o.addProperty("v", names[i]); s.requestRebuild(); }));
        }
        if (tab == 0 || tab == 2) l.add(colour(o, "col", "Colour"));
        if (tab == 2) {
            l.add(onOff(s, o, "gr", "Fade into a second colour"));
            if (bool(o, "gr")) {
                if (str(o, "col2").isEmpty()) o.addProperty("col2", "#22C3E6");
                l.add(colour(o, "col2", "Second colour"));
                l.add(slider(o, "ga", "Which way", "", 0, 0, 345, 15, "\u00b0"));
            }
            l.add(onOff(s, o, "line", "Outline"));
            if (bool(o, "line")) {
                l.add(slider(o, "ow", "Outline thickness", "", 32, 5, 150, 1, ""));
                l.add(new MoreWidgets.ColorPick("Outline colour", () -> str(o, "lc").isEmpty() ? "#000000" : str(o, "lc"), v -> o.addProperty("lc", v), false));
            }
        }
        if (tab == 3) {
            String[] kinds = {"None", "Shadow", "Glow"};
            l.add(new Widgets.Chips(kinds, () -> Math.max(0, List.of(kinds).indexOf(str(o, "fx"))), i -> {
                if (i == 0) { o.remove("fx"); o.remove("fc"); }
                else { o.addProperty("fx", kinds[i]); o.addProperty("fc", i == 1 ? "#000000" : str(o, "col").isEmpty() ? "#FFFFFF" : str(o, "col")); }
                s.requestRebuild();
            }));
            if (!str(o, "fx").isEmpty()) {
                l.add(slider(o, "fs", "How far", "", 8, 1, 40, 1, ""));
                l.add(colour(o, "fc", str(o, "fx") + " colour"));
            }
        }
    }

    private static final String[] MANY = {"One", "Pair", "All over"};

    private static void draw(MenuScreen s, Layout l) {
        Layout[] c = l.split(0.52f);
        c[0].add(new CapeWidgets.Draw(256, CapeDesigner::cape));
        c[0].row(new Widgets.Button(() -> "Zoom out", Theme.Icon.MINUS, false, () -> CapeWidgets.Draw.zoomed() > 1, () -> CapeWidgets.Draw.zoom(CapeWidgets.Draw.zoomed() / 2, 5, 8)),
                new Widgets.Button(() -> "Zoom in", Theme.Icon.PLUS, false, () -> CapeWidgets.Draw.zoomed() < 8, () -> CapeWidgets.Draw.zoom(CapeWidgets.Draw.zoomed() * 2, 5, 8)));
        Layout r = c[1];
        r.add(new Widgets.Heading("Tool", null));
        r.add(new Widgets.Chips(new String[]{"Paint", "Fill", "Rub out", "Take colour", "Line", "Box", "Circle", "Lighter", "Darker", "Swap a colour", "Move it all"}, () -> CapeWidgets.Draw.tool.ordinal(), i -> { CapeWidgets.Draw.tool = CapeWidgets.Tool.values()[i]; s.requestRebuild(); }));
        if (CapeWidgets.Draw.tool == CapeWidgets.Tool.BOX || CapeWidgets.Draw.tool == CapeWidgets.Tool.CIRCLE) r.add(new Widgets.SwitchRow("Filled in", "", () -> CapeWidgets.Draw.filled, () -> CapeWidgets.Draw.filled = !CapeWidgets.Draw.filled));
        r.add(new Widgets.Heading("Brush", null));
        r.add(slide("Size", "", () -> (long) CapeWidgets.Draw.brush, v -> CapeWidgets.Draw.brush = (int) v, 1, 12, 1, ""));
        r.add(new Widgets.SwitchRow("Small squares", "", () -> CapeArt.fine(cape()), () -> { CapeArt.fine(cape(), !CapeArt.fine(cape())); s.requestRebuild(); }));
        r.add(new Widgets.SwitchRow("Both sides at once", "", () -> CapeWidgets.Draw.mirror, () -> CapeWidgets.Draw.mirror = !CapeWidgets.Draw.mirror));
        r.add(new Widgets.Heading("Colours in it", null));
        r.add(new CapeWidgets.Used(CapeDesigner::cape, v -> CapeWidgets.Draw.color = v));
        r.add(new MoreWidgets.ColorPick("Colour", () -> Widgets.hex(CapeWidgets.Draw.color), v -> {
            CapeWidgets.Draw.color = Integer.parseInt(v.substring(1), 16);
            if (CapeWidgets.Draw.tool == CapeWidgets.Tool.ERASE || CapeWidgets.Draw.tool == CapeWidgets.Tool.PICK) CapeWidgets.Draw.tool = CapeWidgets.Tool.PAINT;
        }, false));
        r.add(new Widgets.Button("Clear my drawing", Theme.Icon.TRASH, false, () -> CapeArt.art(cape(), new int[CapeArt.artW(cape()) * CapeArt.artH(cape())])));   // Undo brings it back
        r.add(new Widgets.Note(() -> "Drag on the cape to draw. Right click rubs out. The mouse wheel zooms and the arrow keys look around."));
        l.join(c);
    }

    private static void edge(MenuScreen s, Layout l) {
        chips(s, l, cape(), "es", "Edge", "Solid", "Double", "Dashes", "Stitches", "Glow", "Dots", "Corners", "Zigzag", "Scallops");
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
        for (String k : new String[]{"anim", "adj", "hd", "hpal"}) c.remove(k);
        obj("adj");
        JsonObject a = anim();
        if (r.nextInt(3) == 0) {
            a.addProperty("sec", 30 + r.nextInt(5) * 10);
            CapeEffects.Kind k = CapeEffects.KINDS.get(r.nextInt(CapeEffects.KINDS.size()));
            JsonArray fx = new JsonArray();
            fx.add(args("k", k.name(), "col", Widgets.hex(k.color())));
            a.add("fx", fx);
            if (r.nextBoolean()) a.addProperty("p", CapeArt.PATTERN_MOVES[1 + r.nextInt(CapeArt.PATTERN_MOVES.length - 1)]);
        }
        c.addProperty("es", new String[]{"Solid", "Double", "Dashes", "Stitches", "Glow", "Dots", "Corners", "Zigzag", "Scallops"}[r.nextInt(9)]);
        c.addProperty("ew", r.nextInt(3) == 0 ? 0 : 4 + r.nextInt(6));
        c.addProperty("ec", gold);
        c.addProperty("shine", r.nextInt(3) * 20);
        picked = 0;
        s.requestRebuild();
    }
}
