package vantage.ui.pages;

import vantage.config.BoolOption;
import vantage.config.Extras;
import vantage.config.Extras.*;
import vantage.config.Option;
import vantage.config.Prefs;
import vantage.config.TextOption;
import vantage.tweaks.Cues;
import vantage.tweaks.Screenshots;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widgets;

import java.util.function.BiConsumer;

/** The settings of the small mods Vantage has its own version of (1.3.14-beta.7), a page each. */
final class ExtrasPage extends Page {
    private final String title;
    private final Theme.Icon icon;
    private final BiConsumer<MenuScreen, Layout[]> cards;

    /** The settings that bring up others: the page is built again when one of them changes. */
    private final Option<?>[] openers;

    private ExtrasPage(String title, Theme.Icon icon, BiConsumer<MenuScreen, Layout[]> cards, Option<?>... openers) {
        this.title = title;
        this.icon = icon;
        this.cards = cards;
        this.openers = openers;
    }

    @Override public int shape() {
        int shape = 0;
        for (Option<?> o : openers) shape = shape * 31 + o.get().hashCode();
        return shape;
    }

    @Override public String title() { return title; }

    @Override public Theme.Icon icon() { return icon; }

    @Override public void build(MenuScreen s, Layout l) {
        Layout[] c = l.tight().columns();
        cards.accept(s, c);
        l.join(c);
    }

    private static void card(Layout l, String title, Option<?>... options) {
        l.card(title);
        l.options(java.util.List.of(options));
        l.end();
    }

    private static Widgets.TextBox words(TextOption o, String hint) {
        return new Widgets.TextBox(o.id, hint, o::get, o::set, 300, null);
    }

    static Page light() {
        return new ExtrasPage("Light", Theme.Icon.BULB, (s, c) -> {
            card(c[0], "Fullbright", Light.FULLBRIGHT, Light.STRENGTH, Light.FADE);
            card(c[1], "Night vision", Light.NO_FLASH, Light.NIGHT_VISION);
        });
    }

    static Page overlays() {
        return new ExtrasPage("Screen overlays", Theme.Icon.EYE, (s, c) -> {
            card(c[0], "Screen overlays", Overlays.ENABLED);
            card(c[0], "Fire", Overlays.FIRE, Overlays.FIRE_HEIGHT, Overlays.FIRE_RESISTANT);
            card(c[0], "Vignette", Overlays.VIGNETTE, Overlays.VIGNETTE_STRENGTH, Overlays.VIGNETTE_COLOR, Overlays.VIGNETTE_HEALTH);
            card(c[1], "Over your eyes", Overlays.WATER, Overlays.BLOCK, Overlays.PUMPKIN, Overlays.SNOW, Overlays.PORTAL);
            card(c[1], "Items", Overlays.TOTEM, Overlays.COOLDOWN);
        });
    }

    static Page world() {
        return new ExtrasPage("World", Theme.Icon.GLOBE, (s, c) -> {
            card(c[0], "World", World.ENABLED);
            card(c[0], "Left out", World.FOLIAGE, World.LIGHTNING);
            card(c[0], "Fishing", World.BOBBER, World.LINE);
            card(c[1], "World border", World.BORDER, World.BORDER_COLORED, World.BORDER_COLOR);
        });
    }

    // 1.3.14-beta.11
    static Page zoom() {
        return new ExtrasPage("Zoom", Theme.Icon.SEARCH, (s, c) -> {
            card(c[0], "Zoom", Zoom.ENABLED, Zoom.MODE, Zoom.AMOUNT);
            if (Zoom.SCROLL.on()) card(c[0], "Mouse wheel", Zoom.SCROLL, Zoom.REMEMBER, Zoom.LEVEL);
            else card(c[0], "Mouse wheel", Zoom.SCROLL);
            card(c[0], "Movement", Zoom.STYLE, Zoom.TIME_IN, Zoom.TIME_OUT);
            card(c[1], "While zoomed in", Zoom.SENSITIVITY, Zoom.CINEMATIC, Zoom.STEADY, Zoom.HIDE_HAND, Zoom.HIDE_HUD);
            c[1].card("Good to know");
            c[1].add(new Widgets.Note(() -> "The key is C to start with. Change it in Settings, under Keybinds."));
            c[1].end();
        }, Zoom.SCROLL);
    }

    static Page blur() {
        return new ExtrasPage("Motion blur", Theme.Icon.FILM, (s, c) -> {
            card(c[0], "Motion blur", Blur.ENABLED);
            c[0].card("Quick looks");
            c[0].add(new Widgets.Chips(Blur.LOOKS, Blur::look, Blur::use));
            c[0].end();

            int kind = Blur.KIND.i();
            c[0].card("Kind");
            c[0].add(new Widgets.Chips(Blur.KIND.names, Blur.KIND::i, Blur.KIND::set));
            c[0].add(new Widgets.Note(() -> Blur.ABOUT[Blur.KIND.i()]));
            c[0].add(Widgets.option(Blur.STRENGTH));
            if (kind == Blur.SMOOTH || searching) c[0].add(Widgets.option(Blur.LONG));
            boolean smears = kind == Blur.CAMERA || kind == Blur.FILM;
            if (smears || searching) c[0].add(Widgets.option(Blur.WAY));
            if (kind == Blur.FILM || searching) c[0].add(Widgets.option(Blur.TRAIL));
            if (kind == Blur.ECHO || searching) for (Option<?> o : new Option<?>[]{Blur.ECHO_GAP, Blur.ECHO_FADE}) c[0].add(Widgets.option(o));
            if (kind == Blur.SPEED || searching) c[0].add(Widgets.option(Blur.SPEED_FROM));
            if (smears || kind == Blur.SPEED || searching) for (Option<?> o : new Option<?>[]{Blur.LIMIT, Blur.QUALITY}) c[0].add(Widgets.option(o));
            c[0].end();

            if (searching) card(c[1], "Where it's clear", Blur.MIDDLE, Blur.HAND_TOO, Blur.HAND);
            else card(c[1], "Where it's clear", Blur.MIDDLE, kind == Blur.SMOOTH ? Blur.HAND_TOO : Blur.HAND);
            if (kind == Blur.SPEED && !searching) card(c[1], "When it's clear", Blur.FIGHTS, Blur.ZOOM, Blur.LOW_FPS);
            else card(c[1], "When it's clear", Blur.TURN_FROM, Blur.FIGHTS, Blur.ZOOM, Blur.LOW_FPS);
            c[1].card("Good to know");
            c[1].add(new Widgets.Note(() -> "You can put motion blur on a key in Settings, under Keybinds."));
            c[1].end();
        }, Blur.KIND);
    }

    static Page hitboxes() {
        return new ExtrasPage("Hitboxes", Theme.Icon.HUD, (s, c) -> {
            card(c[0], "Hitboxes", Prefs.Tweaks.HITBOX, Prefs.Tweaks.HITBOX_ALWAYS);
            card(c[0], "Lines", Prefs.Tweaks.HITBOX_STYLE, Prefs.Tweaks.HITBOX_WIDTH, Prefs.Tweaks.HITBOX_FILL);
            card(c[0], "Colours", Prefs.Tweaks.HITBOX_COLOR, Prefs.Tweaks.HITBOX_TARGET);
            card(c[0], "I-frames", shown(Prefs.Tweaks.HITBOX_HURT_ON, Prefs.Tweaks.HITBOX_HURT));
            card(c[1], "Whose", Prefs.Tweaks.HITBOX_PLAYERS, Prefs.Tweaks.HITBOX_MOBS, Prefs.Tweaks.HITBOX_CRYSTALS, Prefs.Tweaks.HITBOX_THROWN, Prefs.Tweaks.HITBOX_OTHER);
            card(c[1], "Fewer at once", Prefs.Tweaks.HITBOX_ONLY_TARGET, Prefs.Tweaks.HITBOX_RANGE);
            card(c[1], "Eyes", shown(Prefs.Tweaks.HITBOX_EYE_LINE, Prefs.Tweaks.HITBOX_EYES, Prefs.Tweaks.HITBOX_LOOK_LINE, Prefs.Tweaks.HITBOX_LOOK));
        }, Prefs.Tweaks.HITBOX_HURT_ON, Prefs.Tweaks.HITBOX_EYE_LINE, Prefs.Tweaks.HITBOX_LOOK_LINE);
    }

    static Page tint() {
        return new ExtrasPage("Damage tint", Theme.Icon.POTION, (s, c) -> {
            card(c[0], "Damage tint", Prefs.Tweaks.TINT, Prefs.Tweaks.TINT_COLOR, Prefs.Tweaks.TINT_STRENGTH, Prefs.Tweaks.TINT_FADE);
            card(c[0], "Rainbow", shown(Prefs.Tweaks.TINT_RAINBOW, Prefs.Tweaks.TINT_RAINBOW_SPEED));
            if (Prefs.Tweaks.TINT_CAUSES.on())
                card(c[1], "By cause", Prefs.Tweaks.TINT_CAUSES, Prefs.Tweaks.TINT_CRIT, Prefs.Tweaks.TINT_ARROW, Prefs.Tweaks.TINT_BLAST, Prefs.Tweaks.TINT_OTHER);
            else card(c[1], "By cause", Prefs.Tweaks.TINT_CAUSES);
        }, Prefs.Tweaks.TINT_CAUSES, Prefs.Tweaks.TINT_RAINBOW);
    }

    /** Pairs of a switch and the setting it brings up: the setting is left out while its switch is off. */
    private static Option<?>[] shown(Option<?>... pairs) {
        java.util.List<Option<?>> out = new java.util.ArrayList<>();
        for (int i = 0; i < pairs.length; i += 2) {
            out.add(pairs[i]);
            if (((BoolOption) pairs[i]).on()) out.add(pairs[i + 1]);
        }
        return out.toArray(new Option<?>[0]);
    }

    private static int kind;

    static Page hand() {
        return new ExtrasPage("Held items", Theme.Icon.SWORD, (s, c) -> {
            card(c[0], "Held items", Hand.ENABLED, Hand.SWING);
            c[0].card("Which items");
            c[0].add(new Widgets.Chips(Hand.KINDS, () -> kind, i -> { kind = i; s.requestRebuild(); }));
            if (kind > 0) c[0].add(Widgets.option(Hand.OWN[kind], s::requestRebuild));
            c[0].end();
            c[1].card(Hand.KINDS[kind]);
            if (kind == 0 || Hand.OWN[kind].on()) {
                for (var o : Hand.POSE[kind]) c[1].add(Widgets.option(o));
                c[1].add(new Widgets.ActionRow("Start over", "", "Reset", false, () -> {
                    for (var o : Hand.POSE[kind]) o.reset();
                    vantage.config.Settings.markDirty();
                }));
            } else c[1].add(new Widgets.Note(() -> "These use the numbers from Everything. Turn on Own position to change them."));
            c[1].end();
        });
    }

    static Page chat() {
        return new ExtrasPage("Chat", Theme.Icon.CHAT, (s, c) -> {
            card(c[0], "Chat", Extras.Chat.ENABLED);
            card(c[0], "Repeated messages", Prefs.Tweaks.STACK_CHAT, Prefs.Tweaks.STACK_STYLE, Prefs.Tweaks.STACK_COLOR);
            card(c[0], "Time", Prefs.Tweaks.CHAT_TIMESTAMPS, Prefs.Tweaks.CHAT_TIME_FORMAT, Prefs.Tweaks.CHAT_TIME_COLOR);
            c[1].card("Hide messages");
            c[1].add(Widgets.option(Extras.Chat.FILTER));
            c[1].add(words(Extras.Chat.WORDS, "Words, with commas between"));
            c[1].end();
            c[1].card("Stop my own messages");
            c[1].add(Widgets.option(Extras.Chat.SEND_FILTER));
            c[1].add(words(Extras.Chat.SEND_WORDS, "Words, with commas between"));
            c[1].end();
        });
    }

    static Page slots() {
        return new ExtrasPage("Slot locks", Theme.Icon.SHIELD, (s, c) -> {
            card(c[0], "Slot locks", Slots.ENABLED, Slots.SOUND, Slots.COLOR);
            c[1].card("How to lock");
            c[1].add(new Widgets.Note(() -> "Open your inventory, hold Left Alt and click a slot. Do it again to unlock it. "
                    + "A locked item can't be moved, dropped or swapped to your other hand."));
            c[1].add(new Widgets.ActionRow("All locks", "", "Unlock", false, () -> { Slots.LOCKED.set(""); s.toast("Every slot is unlocked."); }));
            c[1].end();
        });
    }

    static Page cues() {
        return new ExtrasPage("Kill sounds", Theme.Icon.NOTE, (s, c) -> {
            card(c[0], "Kill, death and win sounds", Extras.Cues.ENABLED, Extras.Cues.KILL, Extras.Cues.DEATH, Extras.Cues.VOLUME);
            c[1].card("Your own sounds");
            c[1].add(new Widgets.Note(() -> "Put kill.ogg or kill.wav, and death.ogg or death.wav, in the sounds folder, then pick Your file."));
            c[1].add(new Widgets.ActionRow("Sounds folder", "", "Open", false, () -> {
                try { java.nio.file.Files.createDirectories(Cues.folder()); } catch (java.io.IOException ignored) {}
                vantage.compat.Mc.openPath(Cues.folder());
            }));
            c[1].add(new Widgets.ActionRow("Kill", "", "Play", false, () -> { if (!Cues.play(Extras.Cues.KILL, "kill")) s.toast("There's no kill.ogg or kill.wav yet."); }));
            c[1].add(new Widgets.ActionRow("Death", "", "Play", false, () -> { if (!Cues.play(Extras.Cues.DEATH, "death")) s.toast("There's no death.ogg or death.wav yet."); }));
            c[1].end();
        });
    }

    static Page stream() {
        return new ExtrasPage("Stream mode", Theme.Icon.FILM, (s, c) -> {
            card(c[0], "Stream mode", Stream.ENABLED, Stream.OWN, Stream.OTHERS, Stream.ADDRESSES, Stream.COORDS);
            c[1].card("Good to know");
            c[1].add(new Widgets.Note(() -> "Only your own screen changes. Set the Toggle stream mode key in Keybinds to flip it quickly."));
            c[1].end();
        });
    }

    static Page shots() {
        return new ExtrasPage("Screenshots", Theme.Icon.PAGE, (s, c) -> {
            card(c[0], "After a screenshot", Shots.BUTTONS, Shots.COPY, Shots.SOUND);
            c[1].card("Your newest");
            var names = Screenshots.newest(12);
            if (names.isEmpty()) c[1].add(new Widgets.Note(() -> "No screenshots yet."));
            for (String n : names) c[1].add(new Widgets.ActionRow(n.replace(".png", ""), "", "Open", false, () -> Screenshots.run("open", n)));
            c[1].add(new Widgets.ActionRow("Screenshots folder", "", "Open", false, () -> vantage.compat.Mc.openPath(Screenshots.folder())));
            c[1].end();
        });
    }
}
