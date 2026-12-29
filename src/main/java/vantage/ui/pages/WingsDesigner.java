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

/** Making wings: which picture they have, its colours and what moves on it (1.3.18). Where they sit and how they flap is the same for everyone. */
final class WingsDesigner {
    private WingsDesigner() {}

    static final String[] STEPS = {"Look", "Picture", "Animation", "Who and when"};
    private static final int PICTURE = 1, ANIMATION = 2;

    static void start(JsonObject o) {
        if (!(o.get("w") instanceof JsonObject)) o.add("w", args("look", Wings.LOOKS.get(0)));
    }

    private static JsonObject w() { return StaffCreate.draft().getAsJsonObject("w"); }

    static void part(MenuScreen s, Layout l, int step) {
        l.card(null, null);
        if (step == PICTURE) picture(s, l);
        else if (step == ANIMATION) animation(s, l);
        else look(s, l);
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
    }

    private static JsonObject anim() {
        if (!(w().get("anim") instanceof JsonObject)) w().add("anim", new JsonObject());
        return w().getAsJsonObject("anim");
    }

    private static void animation(MenuScreen s, Layout l) {
        JsonObject a = anim();
        l.add(new WingsView(110, StaffCreate::draft, () -> null));
        l.add(new Widgets.SwitchRow("Rainbow", "The colours keep changing. Black, white and grey stay as they are.", () -> bool(a, "rainbow"), () -> { a.addProperty("rainbow", !bool(a, "rainbow")); s.requestRebuild(); }));
        CapeDesigner.effects(s, l, a, "wings", 150);   // a wing is smaller than a cape, so they'd hardly be seen
        if (Wings.Design.of(StaffCreate.draft()).paint().moves()) {
            l.add(new Widgets.Heading("Speed", null));
            CapeDesigner.round(l, a);
        }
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
            int ms = 0;
            String wrong = null;
            try {
                CapePictures.Taken t = CapePictures.takeWings(file);
                got = WingsPhoto.place(t.pic(), t.frames());
                ms = t.ms();
            } catch (IllegalArgumentException e) {
                wrong = e.getMessage();
            } catch (Exception | OutOfMemoryError e) {
                vantage.Vantage.LOG.warn("Couldn't read a picture for wings", e);
                wrong = "That picture can't be read.";
            }
            JsonObject g = got;
            String no = wrong;
            int round = ms;
            net.minecraft.client.Minecraft.getInstance().execute(() -> {
                reading = false;
                if (no != null) s.toast(no);
                else if (StaffCreate.isOpen() && StaffCreate.draft() == on) {
                    w().add("photo", g);
                    if (round > 0) anim().addProperty("sec", Math.max(5, Math.min(200, round / 100)));   // as fast as the GIF is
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
            l.add(new CapeWidgets.Drop("PNG, JPG or GIF", () -> reading, () -> choose(s)));
            l.add(new Widgets.Note(() -> "A picture of wings goes on as it is: a pair, or just the left one. Any other picture fills the shape of our wings. A GIF makes animated wings."));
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
        w().add("photo", WingsPhoto.place(p, Math.max(1, (int) num(o, "n")), own, cut));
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

    static void side(Layout l) {
        l.add(new MoreWidgets.Player(166, () -> null).back(() -> Wings.trying(StaffCreate.draft())));
    }
}
