package vantage.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import vantage.compat.Hooks;
import vantage.compat.Mc;
import vantage.config.Extras;

import java.util.ArrayList;
import java.util.List;

/**
 * The game menu with only what you need (1.3.14-beta.7): Back to Game, Vantage, Record, the server's links, Options and
 * Disconnect. What else is worth reaching (Mod Menu, reporting a player, your statistics, and in your own world its options and opening
 * it to LAN) moved into Options.
 */
final class PauseMenu {
    private PauseMenu() {}

    /** The menu's own buttons by the game's name for them. Anything not here or from another mod goes. */
    private static final java.util.Set<String> GONE = java.util.Set.of("gui.advancements", "gui.stats", "menu.sendFeedback", "menu.reportBugs",
            "menu.feedback", "menu.playerReporting", "menu.shareToLan", "menu.multiplayerOptions.button", "options.worldOptions.button", "menu.modded", "modmenu.title", "gui.friends");

    private static Button vantage, record;
    /** Buttons Vantage added to Options, and the game menu's buttons they press. */
    private static final List<Button> extra = new ArrayList<>();
    private static AbstractButton stats, world, lan, leaving;

    private static String key(AbstractWidget w) { return w.getMessage().getContents() instanceof TranslatableContents t ? t.getKey() : ""; }

    static void opened(Screen screen) {
        if (screen instanceof PauseScreen && GameScreens.styled(screen)) {
            confirm(screen);
            stats = world = lan = null;
            record = null;
            Hooks.addButton(screen, vantage = Button.builder(Component.literal("Vantage"), b -> Mc.setScreen(new MenuScreen(screen))).bounds(0, 0, 100, 20).build());
        } else if (screen instanceof OptionsScreen && GameScreens.styled(screen)) options(screen);
    }

    /** Vantage's Record button on this menu, so it lines up with the rest. */
    static void record(Button b) { record = b; }

    /** Asks first when you press Disconnect (an option): the game's own button still does the leaving. */
    private static void confirm(Screen screen) {
        if (!Extras.Quit.CONFIRM.on()) return;
        for (var child : List.copyOf(screen.children())) {
            if (!(child instanceof AbstractButton b) || !(key(b).equals("menu.disconnect") || key(b).equals("menu.returnToMenu"))) continue;
            leaving = b;
            Button ask = Button.builder(b.getMessage(), x -> Mc.setScreen(new ConfirmScreen(yes -> {
                if (yes) b.onPress(new MouseButtonInfo(0, 0));
                else Mc.setScreen(screen);
            }, Component.literal("Leave this " + (Minecraft.getInstance().hasSingleplayerServer() ? "world?" : "server?")),
                    Component.literal(Minecraft.getInstance().hasSingleplayerServer() ? "The world is saved first." : "You can join again from the server list."),
                    Component.literal("Leave"), Component.literal("Stay")))).bounds(0, 0, 204, 20).build();
            Hooks.addButton(screen, ask);
        }
    }

    private static void options(Screen screen) {
        extra.clear();
        Minecraft mc = Minecraft.getInstance();
        Screen mods = modMenu(screen);
        if (mods != null) add(screen, Component.literal("Mods..."), () -> Mc.setScreen(mods));
        if (mc.level == null) return;
        add(screen, Component.translatable("menu.playerReporting"), () -> Mc.setScreen(new SocialInteractionsScreen(screen)));
        for (AbstractButton b : new AbstractButton[]{stats, world, lan})
            if (b != null) add(screen, b.getMessage(), () -> b.onPress(new MouseButtonInfo(0, 0)));
    }

    private static void add(Screen screen, Component text, Runnable press) {
        Button b = Button.builder(text, x -> press.run()).bounds(0, 0, 150, 20).build();
        extra.add(b);
        Hooks.addButton(screen, b);
    }

    /** Mod Menu's list of mods when it's there. */
    private static Screen modMenu(Screen parent) {
        if (!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("modmenu")) return null;
        try {
            return (Screen) Class.forName("com.terraformersmc.modmenu.gui.ModsScreen").getConstructor(Screen.class).newInstance(parent);
        } catch (Throwable t) {
            return null;
        }
    }

    /** Before each draw: other mods add their buttons after ours, and a resize puts the game's back where they were. */
    static void arrange(Screen screen) {
        if (screen instanceof PauseScreen) pause(screen);
        else if (screen instanceof OptionsScreen) layoutOptions(screen);
    }

    private static void pause(Screen screen) {
        AbstractWidget back = null, options = null, leave = null;
        List<AbstractWidget> links = new ArrayList<>();
        for (var child : screen.children()) {
            if (!(child instanceof AbstractWidget w) || w == vantage || w == record) continue;
            if (w == leaving && Extras.Quit.CONFIRM.on()) {
                w.visible = false;
                continue;
            }
            String key = key(w);
            switch (key) {
                case "menu.returnToGame" -> back = w;
                case "menu.options" -> options = w;
                case "menu.disconnect", "menu.returnToMenu" -> leave = w;
                default -> {
                    if (w instanceof AbstractButton b) {
                        if (key.equals("gui.stats")) stats = b;
                        if (key.equals("options.worldOptions.button")) world = b;
                        if (key.equals("menu.shareToLan") || key.equals("menu.multiplayerOptions.button")) lan = b;
                        // small icon buttons, what's on the list, and buttons other mods made their own kind of
                        if (GONE.contains(key) || w.getWidth() < 60 || !w.getClass().getName().startsWith("net.minecraft.")) w.visible = false;
                        else links.add(w);
                    }
                }
            }
        }
        if (back == null) return;
        int x = screen.width / 2 - 102, rows = 3 + links.size() + (options != null ? 1 : 0);
        int y = Math.max(44, screen.height / 2 - rows * 12 - 6);
        y = place(back, x, y, 204);
        if (record != null) {
            place(vantage, x, y, 100);
            y = place(record, x + 104, y, 100);
        } else y = place(vantage, x, y, 204);
        for (AbstractWidget w : links) y = place(w, x, y, 204);
        if (options != null) y = place(options, x, y, 204);
        if (leave != null) place(leave, x, y, 204);
    }

    /** Options in one block: the two buttons from the top, the rest, what moved here from the game menu, then Done. */
    private static void layoutOptions(Screen screen) {
        List<AbstractWidget> grid = new ArrayList<>();
        AbstractWidget done = null, lock = null, difficulty = null;
        for (var child : screen.children()) {
            if (!(child instanceof AbstractWidget w) || w instanceof net.minecraft.client.gui.components.StringWidget || extra.contains(w)) continue;
            if (key(w).equals("gui.done")) done = w;
            else if (w instanceof net.minecraft.client.gui.components.LockIconButton) lock = w;
            else if (w.getWidth() >= 100) grid.add(w);
        }
        if (done == null) return;
        grid.addAll(extra);
        int rows = (grid.size() + 1) / 2, step = Math.max(20, Math.min(24, (screen.height - 84) / rows));
        int y = Math.max(42, (screen.height - rows * step - 28) / 2 + 14), mid = screen.width / 2;
        for (int i = 0; i < grid.size(); i++) place(grid.get(i), i % 2 == 0 ? mid - 154 : mid + 4, y + i / 2 * step, 150);
        for (AbstractWidget w : grid)
            if (lock != null && w instanceof net.minecraft.client.gui.components.CycleButton<?> c && c.getValue() instanceof net.minecraft.world.Difficulty) difficulty = w;
        if (difficulty != null) {
            // the padlock that fixes the difficulty stays next to it
            place(difficulty, difficulty.getX(), difficulty.getY(), 126);
            place(lock, difficulty.getX() + 130, difficulty.getY(), 20);
        }
        place(done, mid - 100, y + rows * step + 6, 200);
    }

    private static int place(AbstractWidget w, int x, int y, int width) {
        w.setX(x);
        w.setY(y);
        w.setWidth(width);
        return y + 24;
    }
}
