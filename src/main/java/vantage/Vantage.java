package vantage;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vantage.combat.Combat;
import vantage.combat.FightTracker;
import vantage.config.Prefs;
import vantage.config.Settings;
import vantage.data.FightRecord;
import vantage.data.Store;
import vantage.compat.Hooks;
import vantage.hud.Hud;
import vantage.hud.HudEditorScreen;
import vantage.replay.Replay3D;
import vantage.replay.Replay3DScreen;
import vantage.replay.ReplayRecorder;
import vantage.ui.MenuScreen;
import vantage.compat.Mc;

/** Vantage 1.1 by KwamiX: fight tracking, HUD, optimizer and replays. */
public class Vantage implements ModInitializer {
    public static final String ID = "vantage";
    /** The version in the jar's fabric.mod.json, so the General page never shows an old number. */
    public static final String VERSION = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("vantage")
            .map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("1.3.3");
    public static final Logger LOG = LoggerFactory.getLogger(ID);

    private static KeyMapping openKey;
    private static KeyMapping crosshairKey;
    private static KeyMapping recordKey;
    private static KeyMapping editHudKey, hideHudKey, aimHudKey, barKey, quickKey;

    public static KeyMapping crosshairKey() { return crosshairKey; }

    public static KeyMapping aimHudKey() { return aimHudKey; }

    /** The key bound to a key mapping as the menus show it ("V"), or null when there's none. */
    public static String keyName(KeyMapping k) {
        try {
            if (k == null || k.isUnbound()) return null;
            return k.getTranslatedKeyMessage().getString();
        } catch (Throwable t) {
            return null;
        }
    }

    /** What to open a few ticks from now: chat closes itself after a command, so screens wait for it. */
    private enum Pending { NONE, MENU, EDITOR, REPLAY }

    private static Pending pending = Pending.NONE;
    private static int pendingTicks;
    private static FightRecord pendingReplay;
    private static boolean pendingCoached;

    private static FightRecord worldReplay;
    private static int worldReplayWait;

    @Override
    public void onInitialize() {
        vantage.compat.Vanadium.firstStart();
        Prefs.init();
        Hud.init();
        Settings.load();
        Hud.migrate();
        Prefs.Appearance.migrate();
        Store.load();

        openKey = Binds.add("Open Vantage", "Opens the HUD editor, with the Mods button to this menu", 344); // Right Shift
        crosshairKey = Binds.add("Toggle custom crosshair", "Turns Vantage's crosshair on or off", -1); // unbound until you pick a key
        recordKey = Binds.add("Start / stop recording", "Records the game to an MP4, or stops recording", 298); // F9
        // 1.3.13
        editHudKey = Binds.add("Edit HUD layout", "Opens the editor to move and resize HUD elements", -1);
        hideHudKey = Binds.add("Hide Vantage HUD", "Hides every Vantage HUD element until you press it again", -1);
        aimHudKey = Binds.add("Toggle Aim HUD", "Turns the Aim HUD on or off", -1);
        // 1.3.15-beta.4
        barKey = Binds.add("Command bar", "Type to open a page, change a setting or act on a player", -1);
        quickKey = Binds.add("Quick actions", "A short list of actions, picked with the number keys", -1);
        vantage.remote.PartyTrip.init();
        vantage.tweaks.Tweaks.init();
        vantage.badge.Roles.init();
        vantage.remote.Live.init();
        vantage.badge.LauncherShare.init();
        vantage.remote.Remote.init();
        vantage.remote.Updater.init();
        vantage.remote.Hub.sendCrashReports();

        ClientTickEvents.END_CLIENT_TICK.register(Vantage::tick);
        // Before your player reads its input: toggle sprint / sneak (only when you turn them on).
        // Movement keys are otherwise left entirely to vanilla.
        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            try {
                vantage.tweaks.Tweaks.startTick(mc);
            } catch (Throwable t) {
                LOG.debug("toggle sprint / sneak failed", t);
            }
        });
        // Before the world ticks, so the replay fighters move in step with real entities
        ClientTickEvents.START_CLIENT_TICK.register(Replay3D::tickActive);
        // Whole-session replays: feed the replay world before it ticks; your own movement after the tick
        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            try {
                vantage.session.SessionPlayer.tick(mc);
            } catch (Throwable t) {
                LOG.warn("Session replay tick failed", t);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(vantage.session.SessionRecorder::tick);
        // Watching a replay through someone's eyes: their hand moves like yours does
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            try {
                vantage.replay.PovView.tick();
            } catch (Throwable t) {
                LOG.debug("replay first-person hand failed", t);
            }
        });

        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            // Also fires for the integrated server's player; only react to you
            if (player == Minecraft.getInstance().player) {
                try {
                    Combat.onAttack(player, entity);
                    vantage.tweaks.InstantSounds.onAttack(player, entity);
                } catch (Throwable t) {
                    LOG.debug("attack capture failed", t);
                }
            }
            return InteractionResult.PASS;
        });

        // UHC coaching: which webs, blocks and buckets you place (read only; the click always goes through unchanged)
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (player == Minecraft.getInstance().player) vantage.coach.ShieldCoach.onUseBlock(player, hand, hit);
            if (player == Minecraft.getInstance().player) vantage.tweaks.InstantSounds.onUseBlock(player, hand, hit);
            return InteractionResult.PASS;
        });
        net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, level, hand) -> {
            if (player == Minecraft.getInstance().player) vantage.coach.ShieldCoach.onUseItem(player, hand);
            if (player == Minecraft.getInstance().player) vantage.coach.GuideCoach.onUseItem(player, hand);
            return InteractionResult.PASS;
        });

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(() -> {
            try {
                vantage.ui.TitleMenuScreen.joined();
            } catch (Throwable t) {
                LOG.debug("couldn't remember where you play", t);
            }
        }));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> FightTracker.markDisconnect());
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> Binds.started(openKey));
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            try {
                if (ReplayRecorder.active != null) ReplayRecorder.active.stop();
                Replay3D.stopActive();
                FightTracker.end();
                vantage.session.SessionRecorder.shutdown();
                vantage.map.WorldMap.save();
            } catch (Throwable t) {
                LOG.warn("Shutdown cleanup failed", t);
            }
            vantage.remote.Updater.onStopping();
            Settings.save();
            Store.saveNow();
        });

        // Kill feed and duel results decide WIN / LOSS on servers that hide deaths
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            try {
                FightTracker.onChat(message.getString());
            } catch (Throwable t) {
                LOG.debug("chat read failed", t);
            }
        });

        // After the world is drawn and before menus: grab the frame for MP4 recording
        Hooks.afterWorld(ReplayRecorder::onWorldRendered);

        // Before the account switcher adds its own button
        ScreenEvents.BEFORE_INIT.register((client, screen, width, height) -> {
            if (screen instanceof net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen) vantage.ui.Accounts.notOnServers();
        });

        // A Vantage button on the title screen, so fights and replays work without a world
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            vantage.ui.GameScreens.opened(screen);
            if (screen instanceof TitleScreen) {
                Button button = Button.builder(Component.literal(vantage.ui.Brand.NAME), b -> Mc.setScreen(new MenuScreen())).bounds(4, 4, 64, 20).build();
                Hooks.addButton(screen, button);
                // the way back from Vanilla menu: what you pick stays
                Hooks.addButton(screen, Button.builder(Component.literal("Vantage menu"), b -> {
                    Prefs.Appearance.TITLE_MENU.set(true);
                    Settings.save();
                    Mc.setScreen(new vantage.ui.TitleMenuScreen());
                }).bounds(72, 4, 98, 20).build());
            } else if (screen instanceof PauseScreen && client.level != null && vantage.session.SessionPlayer.active() == null) {
                // Record / Stop right where you'd look for it
                Button button = Button.builder(recordLabel(), b -> {
                    toggleRecording();
                    b.setMessage(recordLabel());
                }).bounds(4, 4, 110, 20).build();
                vantage.ui.GameScreens.record(button);
                Hooks.addButton(screen, button);
            }
        });

        Hooks.hud(g -> {
            vantage.tweaks.Waypoints.draw(g);
            if (!vantage.tweaks.Zoom.hidesHud()) Hud.render(g);
            vantage.tweaks.Zoom.draw(g);
            vantage.session.SessionHud.draw(g);
            vantage.ui.PartyGo.hud(g);
        });

        Commands.register();
        LOG.info("Vantage {} by KwamiX loaded", VERSION);
    }

    public static void requestMenu() {
        if (!blocked()) schedule(Pending.MENU);
    }

    /** The team blocked this player from Vantage: says so and returns true. */
    private static boolean blocked() {
        if (!vantage.remote.Hub.blockedAll()) return false;
        var b = vantage.remote.Hub.ban();
        say(Minecraft.getInstance(), "The Vantage team blocked you from Vantage" + (b != null && b.has("reason") && !b.get("reason").getAsString().isBlank() ? ": " + b.get("reason").getAsString() : "."));
        return true;
    }

    /** What the Open Vantage key shows first: the HUD editor with its Mods button, unless you picked the menu. */
    private static void openHome() { Mc.setScreen(Prefs.Appearance.OPENS.i() == 1 ? new MenuScreen() : new HudEditorScreen(null)); }

    public static boolean openKeyHeld() { return Mc.keybindDown(openKey); }

    /** Is this key (a GLFW code) the Open Vantage key? Pressing it again closes what it opened. */
    public static boolean isOpenKey(int glfwKey) { return Binds.is(openKey, glfwKey); }

    public static void requestEditor() { schedule(Pending.EDITOR); }

    /** Opens the 3D replay a few ticks from now (after chat closes, when run from a command). */
    public static void requestReplay(FightRecord r) { requestReplay(r, false); }

    /** Opens the 3D replay, coached or not, a few ticks from now. */
    public static void requestReplay(FightRecord r, boolean coached) {
        pendingReplay = r;
        pendingCoached = coached;
        schedule(Pending.REPLAY);
    }

    private static void schedule(Pending p) {
        pending = p;
        pendingTicks = 3;
    }

    /** A replay chosen on the title screen, started once a world has loaded. */
    public static void queueWorldReplay(FightRecord r) {
        worldReplay = r;
        worldReplayWait = 0;
    }

    private static Component recordLabel() {
        return Component.literal(vantage.session.SessionRecorder.recording()
                ? "\u25a0 Stop recording" : "\u25cf Record");
    }

    /** Starts or stops a session recording and says what happened. */
    public static void toggleRecording() {
        boolean was = vantage.session.SessionRecorder.recording();
        String msg = vantage.session.SessionRecorder.toggle();
        boolean ok = was != vantage.session.SessionRecorder.recording();
        Mc.chat(Component.literal((ok ? "\u00a7a" : "\u00a7c") + "[Vantage] " + msg));
    }

    private static void say(Minecraft mc, String msg) {
        Mc.chat(Component.literal("§c[Vantage] " + msg));
    }

    private static void tick(Minecraft mc) {
        vantage.combat.AttackQueue.tick();
        try {
            vantage.remote.Remote.tick(mc);
            vantage.remote.Updater.tick(mc);
            vantage.remote.Hub.tick(mc);
            vantage.remote.Live.tick(mc);
            vantage.badge.LauncherShare.tick(mc);
            vantage.remote.Community.tick(mc);
            vantage.remote.Chats.tick(mc);
            vantage.ui.FriendsPanel.tick(mc);
            vantage.ui.Accounts.tick();
            vantage.ui.pages.ModKeys.tick();
        } catch (Throwable t) {
            LOG.debug("remote config tick failed", t);
        }
        if (worldReplay != null && mc.player != null && mc.level != null) {
            // give the world a moment to load around you before the fighters appear
            if (++worldReplayWait >= 40 && Mc.screen() == null) {
                FightRecord r = worldReplay;
                worldReplay = null;
                String why = Replay3D.open(r, null);
                if (why != null) say(mc, why);
            }
        }
        FightTracker.tick(mc);
        try {
            vantage.combat.RangeTime.tick(mc);
        } catch (Throwable t) {
            LOG.debug("range timing failed", t);
        }
        try {
            vantage.coach.ModeDetect.tick(mc);
        } catch (Throwable t) {
            LOG.debug("gamemode detect failed", t);
        }
        try {
            vantage.coach.Coach.tick(mc);
        } catch (Throwable t) {
            LOG.debug("coach tick failed", t);
        }
        vantage.net.LinkHealth.tick(mc);
        vantage.net.Quiet.tick(mc);
        try {
            vantage.tweaks.Tweaks.endTick(mc);
        } catch (Throwable t) {
            LOG.debug("tweaks tick failed", t);
        }
        Settings.saveIfDirty();
        if (pending != Pending.NONE && --pendingTicks <= 0 && Mc.screen() == null) openPending(mc);
        while (crosshairKey.consumeClick()) Prefs.Crosshair.ENABLED.toggle();
        while (hideHudKey.consumeClick()) Hud.hidden = !Hud.hidden;
        while (aimHudKey.consumeClick()) Hud.PITCH.enabled.toggle();
        while (editHudKey.consumeClick()) {
            if (Mc.screen() == null && mc.level != null) Mc.setScreen(new HudEditorScreen(null));
        }
        while (barKey.consumeClick()) if (Mc.screen() == null && !blocked()) Mc.setScreen(new vantage.ui.pages.CommandBar(false));
        while (quickKey.consumeClick()) if (Mc.screen() == null && !blocked()) Mc.setScreen(new vantage.ui.pages.CommandBar(true));
        while (recordKey.consumeClick()) {
            if (mc.level != null && vantage.session.SessionPlayer.active() == null) toggleRecording();
        }
        while (openKey.consumeClick()) {
            if (Mc.screen() instanceof Replay3DScreen) continue;
            if (Mc.screen() == null && !blocked()) openHome();
        }
    }

    private static void openPending(Minecraft mc) {
        Pending p = pending;
        pending = Pending.NONE;
        switch (p) {
            case MENU -> Mc.setScreen(new MenuScreen());
            case EDITOR -> Mc.setScreen(new HudEditorScreen(null));
            case REPLAY -> {
                FightRecord r = pendingReplay;
                pendingReplay = null;
                String why = pendingCoached ? Replay3D.openCoached(r, null) : Replay3D.open(r, null);
                if (why != null) say(mc, why);
            }
            default -> {}
        }
    }
}
