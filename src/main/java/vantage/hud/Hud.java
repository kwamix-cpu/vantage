package vantage.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import vantage.config.Prefs;
import vantage.config.Settings;

import java.util.List;
import vantage.compat.Gfx;
import vantage.compat.Mc;
import vantage.ui.Theme;

/** All HUD modules, in drawing order, and the in-game drawing of them. */
public final class Hud {
    public static final FightPanel PANEL = new FightPanel();
    public static final HitIndicator HIT = new HitIndicator();
    public static final ComboCounter COMBO = new ComboCounter();
    public static final DirectionLight DIRECTION = new DirectionLight();
    public static final CpsCounter CPS = new CpsCounter();
    public static final HitRegDisplay HITREG = new HitRegDisplay();
    public static final FightSummary SUMMARY = new FightSummary();
    public static final CoachPanel COACH = new CoachPanel();
    public static final HitMap HITMAP = new HitMap();
    public static final ProfileHud PROFILE = new ProfileHud();
    public static final Keystrokes KEYS = new Keystrokes();
    public static final ArmorStatus ARMOR = new ArmorStatus();
    public static final PotionEffects EFFECTS = new PotionEffects();
    public static final FpsPing FPS = new FpsPing();
    /** 1.3.13: ping on its own (it was part of FPS). */
    public static final PingHud PING = new PingHud();
    /** 1.3.13: Aim HUD, the pitch under the crosshair, and their hitbox (1.3.14-beta.11). */
    public static final PitchHud PITCH = new PitchHud();
    // 1.3.3-beta.22: info elements (ideas from EvergreenHUD and PolySprint)
    public static final Coordinates COORDS = new Coordinates();
    public static final SpeedHud SPEED = new SpeedHud();
    public static final ClockHud CLOCK = new ClockHud();
    public static final DayHud DAY = new DayHud();
    public static final MemoryHud MEMORY = new MemoryHud();
    public static final ServerHud SERVER = new ServerHud();
    public static final PlayTime PLAYTIME = new PlayTime();
    public static final SprintStatus SPRINT = new SprintStatus();
    // 1.3.14: the server's sidebar, drawn by Vantage
    public static final ScoreboardHud SCOREBOARD = new ScoreboardHud();

    // 1.3.15-beta.4
    public static final PartyHud PARTY = new PartyHud();

    // 2.0.0: from Aurora Client
    public static final vantage.map.MinimapHud MINIMAP = new vantage.map.MinimapHud();

    // 1.3.7-beta.4: lines the owner writes, sent live in client.json
    public static final CustomText CUSTOM1 = new CustomText(0), CUSTOM2 = new CustomText(1), CUSTOM3 = new CustomText(2), CUSTOM4 = new CustomText(3),
            CUSTOM5 = new CustomText(4), CUSTOM6 = new CustomText(5), CUSTOM7 = new CustomText(6), CUSTOM8 = new CustomText(7);

    public static final List<HudModule> MODULES = List.of(PANEL, HIT, COMBO, DIRECTION, CPS, HITREG, SUMMARY, COACH, HITMAP, PITCH, PROFILE, KEYS, ARMOR, EFFECTS, FPS, PING,
            COORDS, SPEED, CLOCK, DAY, MEMORY, SERVER, PLAYTIME, SPRINT, SCOREBOARD, PARTY, MINIMAP, CUSTOM1, CUSTOM2, CUSTOM3, CUSTOM4,
            CUSTOM5, CUSTOM6, CUSTOM7, CUSTOM8);

    private Hud() {}

    /** Hidden with the "Hide Vantage HUD" key until it's pressed again (not saved). */
    public static boolean hidden;

    public static void init() {}

    /**
     * Runs once after the settings load. Before 1.3.13 FPS and ping were one element with a "Show" choice:
     * whoever showed ping gets the new Ping element, in the same place when it was ping only.
     */
    public static void migrate() {
        int was = FPS.show.i();
        if (was == 1) return; // FPS only: nothing to move (also the mark that this already ran)
        if (FPS.enabled.on()) {
            PING.enabled.set(true);
            if (was == 2) {
                // it showed ping only: Ping takes its place, and FPS goes off
                PING.anchor.set(FPS.anchor.get());
                PING.offX.set(FPS.offX.get());
                PING.offY.set(FPS.offY.get());
                PING.scale.set(FPS.scale.get());
                FPS.enabled.set(false);
            }
        }
        FPS.show.set(1);
        Settings.save();
    }

    public static void render(Gfx g) {
        if (vantage.remote.Hub.blockedAll() || hidden) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        if (vantage.session.SessionPlayer.active() != null) return; // watching a session: the replay is the picture
        if (Mc.screen() instanceof HudEditorScreen) return; // the editor draws previews itself
        // the menu is see-through: modules drawn behind it showed through its rows as stray text
        if (Mc.screen() instanceof vantage.ui.MenuScreen) return;
        Font font = mc.font;
        int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
        Theme.bakeSmall = true;
        try {
            renderModules(g, font, sw, sh);
        } finally {
            Theme.bakeSmall = false;
        }
    }

    /** When the HUD was last drawn, to notice hitches (HUD caching). */
    private static long lastFrame;

    private static void renderModules(Gfx g, Font font, int sw, int sh) {
        int hz = Prefs.Performance.HUD_PICTURE.on() ? Prefs.Performance.hudRefreshHz() : 0;
        long now = System.nanoTime(), maxAge = hz <= 0 ? 0 : 1_000_000_000L / hz;
        // after a hitch (a resource reload swaps fonts and textures), nothing from before it is reused
        long frame = now - lastFrame;
        boolean hitch = frame > 100_000_000L;
        lastFrame = now;
        // 1.3.6-beta.23: the whole HUD as one picture, drawn again at the refresh rate and reused in between
        // 1.3.14: when frames come slower than the refresh rate every one would be drawn twice (the picture, then the screen): skip the picture
        if (!hitch) frameTime += (frame - frameTime) / 16;
        slow = maxAge > 0 && frameTime > (slow ? maxAge * 7 / 10 : maxAge * 9 / 10);
        if (maxAge > 0 && !slow && vantage.compat.HudLayer.frame(g, maxAge, hitch, gg -> drawModules(gg, font, sw, sh))) return;
        drawModules(g, font, sw, sh);
    }

    /** How long frames take, evened out, and whether that's slower than the HUD refreshes. */
    private static long frameTime = 8_000_000L;
    private static boolean slow;

    /** Goes up each time the HUD is drawn: elements work out their size once per drawing. */
    static int pass;

    private static void drawModules(Gfx g, Font font, int sw, int sh) {
        pass++;
        try {
            drawAll(g, font, sw, sh);
        } finally {
            pass++; // sizes asked for outside a drawing are never reused
            drawing = false;
        }
    }

    static boolean drawing;

    private static void drawAll(Gfx g, Font font, int sw, int sh) {
        drawing = true;
        stack(font, sw, sh, false);
        for (HudModule m : MODULES) {
            if (!m.enabled.on() || !m.listed() || !m.visibleNow() || !m.active()) continue;
            if (m == PANEL && !Prefs.Combat.hud()) continue;
            m.render(g, font, sw, sh, false);
        }
    }

    /** The gap between elements stacked in a corner. */
    private static final int STACK_GAP = 3;

    /**
     * Stacks every element still in its starting corner into a tidy column there, top corners downward and
     * bottom corners upward, in the order they're listed. editor: lay out every shown element,
     * not only those active right now, so the editor shows where each will go.
     */
    public static void stack(Font f, int sw, int sh, boolean editor) {
        int[] run = {6, 0, 6, 0, 0, 0, -6, 0, -6};
        for (HudModule m : MODULES) if (!stacksLast(m)) stack(m, run, f, editor);
        for (HudModule m : MODULES) if (stacksLast(m)) stack(m, run, f, editor);
    }

    /** Skill Tier is the tallest by far: at its new place (1.3.14-beta.14) it goes under the others instead of pushing them down. */
    private static boolean stacksLast(HudModule m) { return m == PROFILE && m.offY.isDefault(); }

    private static void stack(HudModule m, int[] run, Font f, boolean editor) {
        m.stackY = Integer.MIN_VALUE;
        if (!m.enabled.on() || !m.autoPlaced() || !m.listed()) return;
        if (!editor && (!m.visibleNow() || !m.active() || (m == PANEL && !Prefs.Combat.hud()))) return;
        int a = m.anchor.i(), h = Math.max(1, Math.round(m.outerHeight(f) * m.scaleF()));
        if (a < 3) { m.stackY = run[a]; run[a] += h + STACK_GAP; }
        else { m.stackY = run[a]; run[a] -= h + STACK_GAP; }
    }

    public static void resetAllLayouts() {
        for (HudModule m : MODULES) m.resetLayout();
        Settings.save();
    }
}
