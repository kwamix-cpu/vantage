package vantage.ui.pages;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import vantage.badge.CapeArt;
import vantage.badge.RoleLook;
import vantage.badge.Roles;
import vantage.ui.CapeWidgets;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.MoreWidgets;
import vantage.ui.Theme;
import vantage.ui.Widget;
import vantage.ui.Widgets;

import java.util.ArrayList;
import java.util.List;

import static vantage.ui.pages.StaffTools.args;
import static vantage.ui.pages.StaffTools.bool;
import static vantage.ui.pages.StaffTools.num;
import static vantage.ui.pages.StaffTools.str;

/** The parts a role is made in (1.3.17-beta.11): your own ones, and how Vantage's own roles look. Only the owner gets here. */
final class RoleDesigner {
    private RoleDesigner() {}

    private static final String[] OWN = {"Start from", "Name and icon", "Colours", "Animation", "What they can do", "Players", "When"}, STANDARD = {"Start from", "Name and icon", "Colours", "Animation", "When"};
    private static final String[] NAMES = {"Owner", "Manager", "Dev", "Admin", "Mod", "Creator", "Tester", "Partner", "Member"};

    private static JsonObject role() { return StaffCreate.draft(); }

    private static Roles.Role base() { return MoreWidgets.RoleView.base(role()); }

    static String[] steps() { return role() != null && base() != null ? STANDARD : OWN; }

    private static JsonObject look() {
        if (!(role().get("look") instanceof JsonObject)) role().add("look", new JsonObject());
        return role().getAsJsonObject("look");
    }

    static void start(JsonObject o) { if (str(o, "color").isEmpty()) o.addProperty("color", "#FFAA00"); }

    private static String player = "";

    static void part(MenuScreen s, Layout l, int step) {
        l.card(null, null);
        switch (steps()[step]) {
            case "Start from" -> from(s, l);
            case "Name and icon" -> name(s, l);
            case "Colours" -> colours(s, l);
            case "Animation" -> animation(s, l);
            case "What they can do" -> {
                l.add(new Widgets.Note(() -> "On top of what their other role lets them do. Anyone with one of these counts as staff."));
                StaffTools.perms(l, p -> StaffCreate.list("perms").contains(p), p -> StaffCreate.toggle("perms", p));
            }
            default -> players(s, l);
        }
        l.end();
    }

    private static final String[][] READY = {
            {"VIP", "#FACC15", "{ic:'Star',c2:'#FEF9C3',an:'Shine',br:'[]'}"}, {"Legend", "#F97316", "{ic:'Flame',c2:'#EF4444',an:'Flow'}"}, {"Champion", "#FFAA00", "{ic:'Trophy',c2:'#FEF08A',fade:true,an:'Shine'}"},
            {"Royal", "#A855F7", "{ic:'Crown',c2:'#F0ABFC',an:'Flow',nc:'#E9D5FF'}"}, {"Ice", "#38BDF8", "{ic:'Snowflake',c2:'#E0F2FE',an:'Sparkle'}"}, {"Rainbow", "#FF5555", "{ic:'Heart',an:'Rainbow',sp:1}"},
            {"Helper", "#4ADE80", "{ic:'Shield',c2:'#15803D',fade:true,thin:true}"}, {"Duelist", "#EF4444", "{ic:'Swords',c2:'#FCA5A5',an:'Pulse',br:'<>'}"}, {"Ghost", "#CBD5E1", "{ic:'Moon',c2:'#64748B',fade:true,ital:true}"}};

    private static void from(MenuScreen s, Layout l) {
        String[] kinds = new String[NAMES.length + 1];
        kinds[0] = "My own role";
        System.arraycopy(NAMES, 0, kinds, 1, NAMES.length);
        l.add(new Widgets.Heading("What to design", null));
        l.add(new Widgets.Chips(kinds, () -> base() == null ? 0 : base().ordinal() + 1, i -> {
            JsonObject o = role();
            String was = base() == null ? "" : NAMES[base().ordinal()];
            if (i == 0) { o.remove("base"); if (str(o, "name").equals(was)) o.remove("name"); }
            else {
                Roles.Role r = Roles.Role.values()[i - 1];
                o.addProperty("base", r.key);
                if (str(o, "name").isBlank() || str(o, "name").equals(was)) o.addProperty("name", NAMES[i - 1]);
                o.addProperty("color", Widgets.hex(r.color));
                for (String k : new String[]{"names", "perms"}) o.remove(k);
            }
            s.fresh();
        }));
        l.add(new Widgets.Note(() -> base() == null ? "Your own role goes in front of the names you pick, and can let them use staff tools." : "This changes how " + NAMES[base().ordinal()] + " looks for everyone who has it. Who has it and what they can do stay as they are."));
        l.add(new Widgets.Heading("Start from a look", null));
        List<Widget> cards = new ArrayList<>();
        for (String[] x : READY) {
            JsonObject o = args("name", x[0], "color", x[1]);
            o.add("look", JsonParser.parseString(x[2]));
            cards.add(new MoreWidgets.LookCard(o, "roles", false, true, "Use this look", () -> {
                boolean word = bool(look(), "word");
                role().remove("look");
                StaffCreate.use(s, o.deepCopy());
                if (word) look().addProperty("word", true);
            }));
        }
        l.grid(3, cards);
    }

    private static final String[] AROUND = {"Nothing", "[ ]", "( )", "< >", "{ }", "| |", "- -", "* *"};

    private static void name(MenuScreen s, Layout l) {
        JsonObject k = look();
        l.add(new Widgets.TextBox("create.roles.name", base() == null ? "Role name" : "Its word", () -> str(role(), "name"), v -> StaffCreate.put("name", v), 16, Theme.Icon.TYPE));
        if (base() != null) l.add(flag(s, k, "word", "Show the word", "Off: only the icon goes in front of their name"));
        l.add(new Widgets.Heading("Icon", str(k, "ic").isEmpty() ? "None" : str(k, "ic")));
        String[] names = CapeArt.symbols();
        l.add(new CapeWidgets.Pictures(names, CapeWidgets::symbols, CapeWidgets.SYMBOL, CapeWidgets.SYMBOL, 22, 22, () -> List.of(names).indexOf(str(k, "ic")), i -> {
            if (names[i].equals(str(k, "ic"))) k.remove("ic"); else k.addProperty("ic", names[i]);
            s.requestRebuild();
        }));
        l.add(new Widgets.Note(() -> "Click the one that's on to take it off."));
        l.add(new Widgets.Heading("Letters", null));
        l.grid(3, List.of(flag(s, k, "thin", "Thin", ""), flag(s, k, "ital", "Slanted", ""), flag(s, k, "under", "Underlined", "")));
        l.add(new Widgets.Heading("Around the letters", null));
        l.add(new Widgets.Chips(AROUND, () -> Math.max(0, List.of(RoleLook.AROUND).indexOf(str(k, "br"))), i -> { if (i == 0) k.remove("br"); else k.addProperty("br", RoleLook.AROUND[i]); }));
    }

    private static Widget flag(MenuScreen s, JsonObject o, String k, String name, String what) {
        return new Widgets.SwitchRow(name, what, () -> bool(o, k), () -> { if (bool(o, k)) o.remove(k); else o.addProperty(k, true); s.requestRebuild(); });
    }

    private static void colours(MenuScreen s, Layout l) {
        JsonObject k = look();
        l.add(new MoreWidgets.ColorPick("Colour", () -> str(role(), "color"), v -> StaffCreate.put("color", v), false));
        l.add(flag(s, k, "fade", "Fade into a second colour", "From the first letter to the last"));
        if (bool(k, "fade") || two(str(k, "an"))) {
            if (str(k, "c2").isEmpty()) k.addProperty("c2", "#FFFFFF");
            l.add(new MoreWidgets.ColorPick("Second colour", () -> str(k, "c2"), v -> k.addProperty("c2", v), false));
        }
        l.add(new MoreWidgets.ColorPick("Colour of the player's name", () -> str(k, "nc"), v -> { if (v.isEmpty()) k.remove("nc"); else k.addProperty("nc", v); }, true));
    }

    /** The animations that go between the two colours. */
    private static boolean two(String move) { return move.equals("Flow") || move.equals("Pulse"); }

    private static final String[] MOVES = {"Stay still", "Colours flow", "Pulse", "Rainbow", "Shine", "Blink", "Sparkle"}, SPEEDS = {"Slow", "Normal", "Quick", "Fast", "Very fast"};

    private static void animation(MenuScreen s, Layout l) {
        JsonObject k = look();
        l.add(new Widgets.Heading("What it does", null));
        l.add(new Widgets.Chips(MOVES, () -> Math.max(0, List.of(RoleLook.MOVES).indexOf(str(k, "an"))), i -> {
            if (i == 0) k.remove("an"); else k.addProperty("an", RoleLook.MOVES[i]);
            if (two(str(k, "an")) && str(k, "c2").isEmpty()) k.addProperty("c2", "#FFFFFF");
            s.requestRebuild();
        }));
        if (str(k, "an").isEmpty()) return;
        l.add(new Widgets.Heading("Speed", null));
        l.add(new Widgets.Chips(SPEEDS, () -> (int) (num(k, "sp") == 0 ? 2 : num(k, "sp")) - 1, i -> k.addProperty("sp", i + 1)));
        if (two(str(k, "an"))) l.add(new MoreWidgets.ColorPick("Second colour", () -> str(k, "c2"), v -> k.addProperty("c2", v), false));
    }

    private static void players(MenuScreen s, Layout l) {
        List<String> all = StaffCreate.list("names");
        l.add(new Widgets.Heading("Who has this role", all.size() + (all.size() == 1 ? " player" : " players")));
        l.add(new Widgets.TextBox("create.roles.player", "A player's name", () -> player, v -> player = v, 200, Theme.Icon.PEOPLE));
        l.add(new Widgets.Button("Add", Theme.Icon.PLUS, true, () -> {
            for (String n : player.split("[,\\s]+")) {
                if (n.isBlank()) continue;
                if (!n.matches("[A-Za-z0-9_]{1,16}")) { s.toast("\"" + n + "\" isn't a player name."); return; }
                if (StaffCreate.list("names").stream().noneMatch(n::equalsIgnoreCase)) StaffCreate.toggle("names", n);
            }
            player = "";
            s.requestRebuild();
        }));
        List<Widget> cells = new ArrayList<>();
        for (String n : all) cells.add(new Widgets.ActionRow(n, "", "Remove", false, () -> { StaffCreate.toggle("names", n); s.requestRebuild(); }));
        l.grid(2, cells);
        if (all.isEmpty()) l.add(new Widgets.Note(() -> "Nobody yet. Type a name, or a few with commas, and press Add."));
    }

    static void side(Layout l) { l.add(new MoreWidgets.RoleView(RoleDesigner::role)); }
}
