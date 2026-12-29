package vantage.ui.pages;

import com.google.gson.JsonObject;
import vantage.badge.CapePictures;
import vantage.badge.Wings;
import vantage.badge.WingsPhoto;
import vantage.ui.CapeWidgets;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.MoreWidgets;
import vantage.ui.Theme;
import vantage.ui.Widget;
import vantage.ui.Widgets;
import vantage.ui.WingsView;

import java.util.ArrayList;
import java.util.List;

import static vantage.ui.pages.CapeDesigner.slider;
import static vantage.ui.pages.StaffTools.args;
import static vantage.ui.pages.StaffTools.bool;
import static vantage.ui.pages.StaffTools.num;
import static vantage.ui.pages.StaffTools.str;

/** Making wings: which picture they have, their colours, and how they flap (1.3.18). */
final class WingsDesigner {
    private WingsDesigner() {}

    static final String[] STEPS = {"Look", "Picture", "Flapping", "Who and when"};
    private static final int PICTURE = 1;
    /** Ways to flap to start from: speed, how far, tips. */
    private static final String[] MOVES = {"Normal", "Calm", "Fast", "Big", "Still"};
    private static final int[][] MOVE = {{100, 100, 100}, {45, 60, 70}, {200, 70, 90}, {80, 170, 150}, {0, 100, 100}};

    static void start(JsonObject o) {
        if (!(o.get("w") instanceof JsonObject)) o.add("w", args("look", Wings.LOOKS.get(0)));
    }

    private static JsonObject w() { return StaffCreate.draft().getAsJsonObject("w"); }

    static void part(MenuScreen s, Layout l, int step) {
        l.card(null, null);
        switch (step) {
            case 0 -> look(s, l);
            case PICTURE -> picture(s, l);
            default -> flapping(s, l);
        }
        l.end();
    }

    private static void look(MenuScreen s, Layout l) {
        List<Widget> cards = new ArrayList<>();
        for (int i = 0; i < Wings.LOOKS.size(); i++) {
            String look = Wings.LOOKS.get(i);
            cards.add(new MoreWidgets.LookCard(args("name", Wings.NAMES.get(i), "w", args("look", look)), "wings", photo() == null && look.equals(str(w(), "look")), true, "Use these wings",
                    () -> { w().addProperty("look", look); w().remove("photo"); s.requestRebuild(); }));
        }
        l.grid(3, cards);
        l.row(new Widgets.Button("Use my own picture", Theme.Icon.PLUS, true, () -> { StaffCreate.step(PICTURE); s.fresh(); }),
                new Widgets.Button("Save these as a PNG file", Theme.Icon.PAGE, false, () -> export(s)));
        l.add(new Widgets.Heading("Colours", null));
        l.add(slider(w(), "hue", "Change the colours", "Turns every colour into another one", 0, 0, 360, 5, "\u00b0"));
        l.grid(2, List.of(slider(w(), "sat", "Colour", "", 100, 0, 200, 5, "%"), slider(w(), "lit", "Brightness", "", 100, 30, 170, 5, "%")));
        l.add(new Widgets.SwitchRow("Glow in the dark", "", () -> bool(w(), "glow"), () -> w().addProperty("glow", !bool(w(), "glow"))));
        l.add(new Widgets.Heading("Size and place", null));
        l.add(slider(w(), "size", "Size", "", 100, 50, 200, 5, "%"));
        l.grid(2, List.of(slider(w(), "up", "Higher or lower", "", 0, -4, 4, 1, ""), slider(w(), "sweep", "Pointing back", "", 10, 0, 70, 5, "\u00b0")));
        l.add(slider(w(), "flat", "Lying flat", "All the way: they lie back from the shoulders. None: they hang down your back", 100, 0, 100, 5, "%"));
    }

    // ------------------------------------------------------------------ your own picture

    private static volatile boolean reading;

    private static JsonObject photo() { return w().get("photo") instanceof JsonObject o ? o : null; }

    /** Makes the wings that are open out of a picture file. */
    static void take(MenuScreen s, java.nio.file.Path file) {
        if (reading) return;
        reading = true;
        JsonObject on = StaffCreate.draft();
        StaffCreate.step(PICTURE);
        s.fresh();
        vantage.data.Io.run(() -> {
            JsonObject got = null;
            String wrong = null;
            try {
                got = WingsPhoto.place(CapePictures.takeWings(file).pic());
            } catch (IllegalArgumentException e) {
                wrong = e.getMessage();
            } catch (Exception | OutOfMemoryError e) {
                vantage.Vantage.LOG.warn("Couldn't read a picture for wings", e);
                wrong = "That picture can't be read.";
            }
            JsonObject g = got;
            String no = wrong;
            net.minecraft.client.Minecraft.getInstance().execute(() -> {
                reading = false;
                if (no != null) s.toast(no);
                else if (StaffCreate.isOpen() && StaffCreate.draft() == on) {
                    w().add("photo", g);
                    for (String k : new String[]{"hue", "sat", "lit"}) w().remove(k);   // the picture as it is
                }
                s.requestRebuild();
            });
        });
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

    private static void picture(MenuScreen s, Layout l) {
        JsonObject o = photo();
        if (o == null) {
            l.add(new CapeWidgets.Drop("PNG or JPG", () -> reading, () -> choose(s)));
            l.add(new Widgets.Note(() -> "A picture of wings goes on as it is: a pair, or just the left one. Any other picture fills the shape of our wings."));
            return;
        }
        l.add(new WingsView(110, StaffCreate::draft, WingsDesigner::photo));
        l.add(new Widgets.Note(() -> "Drag to move. Use the mouse wheel to change the size."));
        l.row(new Widgets.Button("Change", Theme.Icon.PLUS, true, () -> choose(s)), new Widgets.Button("Take off", Theme.Icon.TRASH, false, () -> { w().remove("photo"); s.requestRebuild(); }));
        l.add(new Widgets.SwitchRow("It's a picture of wings", "Off: it fills the shape of our wings", () -> bool(o, "own"), () -> again(s, o, !bool(o, "own"), (int) num(o, "cut"))));
        l.add(new Widgets.SwitchRow("Take out the background", "For wings on a plain colour", () -> num(o, "cut") > 0, () -> again(s, o, bool(o, "own"), num(o, "cut") > 0 ? 0 : 20)));
        if (num(o, "cut") > 0) l.add(slider(o, "cut", "How much to take out", "Lower it if parts of your picture go missing", 20, 2, 100, 2, "%"));
        l.add(new Widgets.Heading("Place", null));
        l.grid(2, List.of(slider(o, "s", "Size", "", 100, 10, 400, 5, "%"), slider(o, "wide", "Stretch sideways", "", 100, 25, 400, 5, "%"),
                slider(o, "x", "Left or right", "", 0, -100, 100, 1, "%"), slider(o, "y", "Up or down", "", 0, -100, 100, 1, "%")));
        l.add(slider(o, "r", "Turn", "", 0, 0, 359, 1, "\u00b0"));
        l.grid(2, List.of(onOff(o, "flip", "Mirror it"), onOff(o, "crisp", "Sharp pixels, for pixel art")));
        l.add(new Widgets.SwitchRow("Draw bones on it", "", () -> bool(o, "bones"), () -> { o.addProperty("bones", !bool(o, "bones")); s.requestRebuild(); }));
        if (bool(o, "bones")) l.add(new MoreWidgets.ColorPick("Colour of the bones", () -> str(o, "bc").isEmpty() ? "#1B1220" : str(o, "bc"), v -> o.addProperty("bc", v), false));
    }

    private static Widget onOff(JsonObject o, String k, String name) { return new Widgets.SwitchRow(name, "", () -> bool(o, k), () -> o.addProperty(k, !bool(o, k))); }

    /** Finds its place again, as another kind of picture. */
    private static void again(MenuScreen s, JsonObject o, boolean own, int cut) {
        CapePictures.Pic p = CapePictures.get(str(o, "id"));
        if (p == null) { s.toast("The picture is still loading."); return; }
        w().add("photo", WingsPhoto.place(p, own, cut));
        s.requestRebuild();
    }

    /** Writes the wings to a file in the game's folder: both wings, to draw over and bring back. */
    private static void export(MenuScreen s) {
        Wings.Paint p = Wings.Design.of(StaffCreate.draft()).paint();
        if (p.own() != null && !p.own().here()) { s.toast("The picture is still loading."); return; }
        String name = str(StaffCreate.draft(), "name").replaceAll("[^A-Za-z0-9 _-]", "").trim();
        java.nio.file.Path to = net.minecraft.client.Minecraft.getInstance().gameDirectory.toPath().resolve("vantage-wings").resolve((name.isEmpty() ? "wings" : name) + ".png");
        s.toast("Saving...");
        vantage.data.Io.run(() -> {
            String said = "Saved in your Minecraft folder: vantage-wings/" + to.getFileName();
            try {
                java.nio.file.Files.createDirectories(to.getParent());
                java.nio.file.Files.write(to, Wings.file(p));
            } catch (java.io.IOException e) {
                said = "Couldn't save it: " + e.getMessage();
            }
            String t = said;
            net.minecraft.client.Minecraft.getInstance().execute(() -> s.toast(t));
        });
    }

    // ------------------------------------------------------------------ how they flap

    private static void flapping(MenuScreen s, Layout l) {
        l.add(new Widgets.Heading("Start from", null));
        l.add(new Widgets.Chips(MOVES, WingsDesigner::move, i -> {
            String[] k = {"speed", "flap", "fold"};
            for (int j = 0; j < 3; j++) w().addProperty(k[j], MOVE[i][j]);
            s.requestRebuild();
        }));
        l.add(new Widgets.Heading("Change it", null));
        l.add(slider(w(), "speed", "Speed", "", 100, 0, 300, 5, "%"));
        l.add(slider(w(), "flap", "How far they flap", "", 100, 0, 200, 5, "%"));
        l.add(slider(w(), "fold", "How far the tips bend", "", 100, 0, 200, 5, "%"));
    }

    /** Which of the ways to flap it is now, -1 for your own. */
    private static int move() {
        Wings.Design d = Wings.Design.of(StaffCreate.draft());
        for (int i = 0; i < MOVE.length; i++) if (d.speed() == MOVE[i][0] && d.flap() == MOVE[i][1] && d.fold() == MOVE[i][2]) return i;
        return -1;
    }

    static void side(Layout l) {
        l.add(new MoreWidgets.Player(166, () -> null).back(() -> Wings.trying(StaffCreate.draft())));
    }
}
