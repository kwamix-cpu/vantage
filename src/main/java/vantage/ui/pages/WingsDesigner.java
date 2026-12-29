package vantage.ui.pages;

import com.google.gson.JsonObject;
import vantage.badge.Wings;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.MoreWidgets;
import vantage.ui.Theme;
import vantage.ui.Widget;
import vantage.ui.Widgets;

import java.util.ArrayList;
import java.util.List;

import static vantage.ui.pages.CapeDesigner.slider;
import static vantage.ui.pages.StaffTools.args;
import static vantage.ui.pages.StaffTools.bool;
import static vantage.ui.pages.StaffTools.str;

/** Making wings: which picture they have, their colours, and how they flap (1.3.18). */
final class WingsDesigner {
    private WingsDesigner() {}

    static final String[] STEPS = {"Look", "Flapping", "Who and when"};
    /** Ways to flap to start from: speed, how far, tips. */
    private static final String[] MOVES = {"Normal", "Calm", "Fast", "Big", "Still"};
    private static final int[][] MOVE = {{100, 100, 100}, {45, 60, 70}, {200, 70, 90}, {80, 170, 150}, {0, 100, 100}};

    static void start(JsonObject o) {
        if (!(o.get("w") instanceof JsonObject)) o.add("w", args("look", Wings.LOOKS.get(0)));
    }

    private static JsonObject w() { return StaffCreate.draft().getAsJsonObject("w"); }

    static void part(MenuScreen s, Layout l, int step) {
        l.card(null, null);
        if (step == 0) look(s, l); else flapping(s, l);
        l.end();
    }

    private static void look(MenuScreen s, Layout l) {
        List<Widget> cards = new ArrayList<>();
        for (int i = 0; i < Wings.LOOKS.size(); i++) {
            String look = Wings.LOOKS.get(i);
            cards.add(new MoreWidgets.LookCard(args("name", Wings.NAMES.get(i), "w", args("look", look)), "wings", look.equals(str(w(), "look")), true, "Use these wings",
                    () -> { w().addProperty("look", look); s.requestRebuild(); }));
        }
        l.grid(3, cards);
        l.add(new Widgets.Heading("Colours", null));
        l.add(slider(w(), "hue", "Change the colours", "Turns every colour into another one", 0, 0, 360, 5, "\u00b0"));
        l.grid(2, List.of(slider(w(), "sat", "Colour", "", 100, 0, 200, 5, "%"), slider(w(), "lit", "Brightness", "", 100, 30, 170, 5, "%")));
        l.add(new Widgets.SwitchRow("Glow in the dark", "", () -> bool(w(), "glow"), () -> w().addProperty("glow", !bool(w(), "glow"))));
        l.add(new Widgets.Heading("Size and place", null));
        l.add(slider(w(), "size", "Size", "", 100, 50, 200, 5, "%"));
        l.grid(2, List.of(slider(w(), "up", "Higher or lower", "", 0, -4, 4, 1, ""), slider(w(), "sweep", "Pointing back", "", 10, 0, 70, 5, "\u00b0")));
        l.add(slider(w(), "flat", "Lying flat", "All the way: they lie back from the shoulders. None: they hang down your back", 100, 0, 100, 5, "%"));
    }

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
