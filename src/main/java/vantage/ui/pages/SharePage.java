package vantage.ui.pages;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import vantage.config.Profiles;
import vantage.remote.Hub;
import vantage.remote.Live;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widget;
import vantage.ui.Widgets;

import java.util.List;
import java.util.Locale;

import static vantage.ui.pages.StaffTools.args;
import static vantage.ui.pages.StaffTools.num;
import static vantage.ui.pages.StaffTools.str;

/** Give a profile to someone with a short code, or use a code you got (1.3.15-beta.9). */
public final class SharePage extends Page {
    static String stopping = "";
    private static String pick, code = "";
    private static boolean busy;
    /** Your shared profiles as the server last said, and for which sign-in that was. */
    private static JsonObject shared;
    private static int sharedFor = -1;
    private static long askedAt;

    @Override public String title() { return "Profile sharing"; }

    @Override public Theme.Icon icon() { return Theme.Icon.PEOPLE; }

    @Override public void build(MenuScreen s, Layout l) {
        l.tight();
        if (StaffTools.needSignIn(s, l)) return;
        if (sharedFor != Hub.signIns()) { sharedFor = Hub.signIns(); shared = null; load(); }
        else if (shared != null && shared.has("error") && System.currentTimeMillis() - askedAt > 10_000) load();   // it didn't work last time
        List<String> all = Profiles.list();
        if (pick == null || !all.contains(pick)) pick = Profiles.active();

        l.card("Share a profile");
        l.add(new Widgets.Chips(all.toArray(new String[0]), () -> all.indexOf(pick), i -> { pick = all.get(i); s.requestRebuild(); }));
        l.add(new Widgets.Button(() -> busy ? "Sharing..." : "Share " + pick, Theme.Icon.PLAY, true, () -> !busy, () -> share(s)));
        l.add(new Widgets.Note(() -> "Your settings, colours and HUD layout. Names, words and anything else you typed stay with you."));
        l.end();

        l.card("Use a code");
        l.row(new Widgets.TextBox("share.code", "A code, like K7PM2XQD", () -> code, v -> code = v.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", ""), 8, Theme.Icon.PEOPLE),
                new Widgets.Button("Add this profile", Theme.Icon.PLUS, false, () -> get(s)));
        l.end();

        List<JsonElement> rows = shared == null ? List.of() : StaffTools.rows(shared).asList();
        l.card("Your shared profiles", shared == null || !shared.has("max") ? null : rows.size() + " of " + num(shared, "max") + " used");
        if (shared == null) l.add(new Widgets.Note(() -> "Loading..."));
        else if (shared.has("error")) l.add(new Widgets.Note(() -> "Couldn't load them: " + str(shared, "error") + "."));
        else if (rows.isEmpty()) l.add(new Widgets.Note(() -> "You aren't sharing any profiles yet. Share one above to get a code."));
        for (JsonElement e : rows) l.add(new Row(e.getAsJsonObject(), s));
        l.end();
    }

    private static void load() {
        askedAt = System.currentTimeMillis();
        Live.act("profile_list", null, r -> { shared = r; StaffTools.rebuild(); });
    }

    private static void share(MenuScreen s) {
        JsonObject set = Profiles.toShare(pick);
        if (set == null) { s.toast("Couldn't read " + pick + "."); return; }
        JsonObject a = args("name", pick);
        a.add("set", set);
        busy = true;
        Live.act("profile_share", a, r -> {
            busy = false;
            if (r.has("error")) s.toast("Couldn't: " + str(r, "error") + ".");
            else {
                Minecraft.getInstance().keyboardHandler.setClipboard(str(r, "code"));
                s.toast("The code is " + str(r, "code") + ". It's copied, so you can paste it to a friend.");
                load();
            }
            StaffTools.rebuild();   // the menu may have been closed and opened again by now
        });
    }

    private static void get(MenuScreen s) {
        if (code.length() != 8) { s.toast("A code has 8 letters and numbers."); return; }
        Live.act("profile_get", args("code", code), r -> {
            if (r.has("error") || !(r.get("set") instanceof JsonObject set)) { s.toast("Couldn't: " + str(r, "error") + "."); return; }
            String n = Profiles.add(str(r, "name"), set);
            s.toast(n == null ? "Couldn't save it." : "Added " + n + " from " + str(r, "by") + ". Click it on the left to use it.");
            if (n != null) code = "";
            StaffTools.rebuild();   // the menu may have been closed and opened again by now
        });
    }

    /** One you're sharing: its name and code, Copy and Stop. */
    private static final class Row extends Widget {
        private static final int BTN = 46;
        private final String name, code;
        private final long at;
        private final MenuScreen s;

        Row(JsonObject o, MenuScreen s) {
            super(26);
            this.name = str(o, "name");
            this.code = str(o, "code");
            this.at = num(o, "at");
            this.s = s;
        }

        private int copyX() { return x + w - 2 * BTN - 10; }

        private int stopX() { return x + w - BTN - 6; }

        @Override public void render(Ctx c) {
            Theme.box(c.g, x, y, w, h, hoverColor(c, Theme.ROW, Theme.ROW_HOVER));
            Theme.text(c.g, c.font, Theme.fit(c.font, name, 114), x + 9, y + 9, Theme.TEXT);
            Theme.text(c.g, c.font, code, x + 130, y + 9, Theme.accentSoft());
            Theme.small(c.g, c.font, StaffTools.ago(at), x + 200, y + 10, Theme.DIM);
            Widgets.button(c.g, c.font, copyX(), y + 5, BTN, 16, "Copy", null, false, Theme.inside(c.mx, c.my, copyX(), y + 5, BTN, 16), true);
            Widgets.button(c.g, c.font, stopX(), y + 5, BTN, 16, stopping.equals(code) ? "Sure?" : "Stop", null, false, Theme.inside(c.mx, c.my, stopX(), y + 5, BTN, 16), true);
        }

        @Override public boolean click(Ctx c, int b) {
            if (b != 0) return false;
            if (Theme.inside(c.mx, c.my, copyX(), y + 5, BTN, 16)) {
                clickSound();
                Minecraft.getInstance().keyboardHandler.setClipboard(code);
                s.toast("Copied " + code + ".");
                return true;
            }
            if (!Theme.inside(c.mx, c.my, stopX(), y + 5, BTN, 16)) return false;
            clickSound();
            if (!stopping.equals(code)) { stopping = code; return true; }
            stopping = "";
            Live.act("profile_stop", args("code", code), r -> {
                s.toast(r.has("error") ? "Couldn't: " + str(r, "error") + "." : "That code doesn't work any more.");
                load();
            });
            return true;
        }
    }
}
