package vantage.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.world.effect.MobEffectInstance;
import vantage.config.BoolOption;
import vantage.ui.Theme;
import vantage.compat.Gfx;

import java.util.ArrayList;
import java.util.List;

/**
 * Your active potion effects. Since 1.3.14-beta.22 each one is its icon with the name and the time under it, and the
 * icons are on the side of the screen it's on; the Panel style is the one from before, with a bar that empties.
 */
public final class PotionEffects extends HudModule {
    final vantage.config.ChoiceOption style = own(new vantage.config.ChoiceOption("hud.effects.style", "Style", "Icons with the time under the name, or a panel with time bars", 0, "Icons", "Panel"));
    final vantage.config.ChoiceOption side = own(new vantage.config.ChoiceOption("hud.effects.side", "Icon side", "Automatic: on the right when it's on the right of the screen", 0, "Automatic", "Left", "Right"), this::icons);
    final BoolOption behind = own(new BoolOption("hud.effects.behind", "Background", "A dark panel behind the icons", false), this::icons);
    final BoolOption bars = own(new BoolOption("hud.effects.bars", "Time bars", "A bar under each effect that empties as it runs out", true), () -> !icons());
    final BoolOption blink = own(new BoolOption("hud.effects.blink", "Warn when ending", "The time turns red and blinks in an effect's last 10 seconds", true));

    // 1.3.13
    final BoolOption showLevel = own(new BoolOption("hud.effects.level", "Show level", "The II, III after the name", true));
    final BoolOption showTime = own(new BoolOption("hud.effects.time", "Show time left", "The time under or beside the name", true));
    final BoolOption effectColours = own(new BoolOption("hud.effects.colours", "Effect colours", "Colour the names by effect (off: plain text)", false));
    final BoolOption hideInfinite = own(new BoolOption("hud.effects.hideInfinite", "Hide endless effects", "Hide effects that never run out (from beacons or the server)", false));
    final vantage.config.ChoiceOption sort = own(new vantage.config.ChoiceOption("hud.effects.sort", "Order", "Which effect comes first", 0, "As the game lists them", "Least time left", "Most time left", "By name"));
    final vantage.config.IntOption maxShown = own(new vantage.config.IntOption("hud.effects.max", "Most shown", "At most this many effects", 10, 1, 20, 1, String::valueOf));
    final vantage.config.IntOption warnAt = own(new vantage.config.IntOption("hud.effects.warnAt", "Warn from", "How long before the end an effect starts to blink", 10, 3, 60, 1, v -> v + " s"));
    final vantage.config.IntOption width = own(new vantage.config.IntOption("hud.effects.width", "Width", "How wide the panel is", 124, 80, 200, 4, v -> v + " px"), () -> !icons());

    // 1.3.14
    final vantage.config.BoolOption dots = own(new vantage.config.BoolOption("hud.effects.dots", "Dots", "A dot in the effect's colour in front", true), () -> !icons());
    final vantage.config.ChoiceOption filter = own(new vantage.config.ChoiceOption("hud.effects.filter", "Which effects", "All of them, or only the good or bad ones", 0, "All", "Only good", "Only bad"));
    final BoolOption hideGame = own(new BoolOption("hud.effects.hideGame", "Hide Minecraft's icons", "Leave out the game's own effect icons in the top right corner", true));
    final vantage.config.IntOption spacing = own(new vantage.config.IntOption("hud.effects.spacing", "Extra spacing", "Extra room between effects", 0, 0, 8, 1, v -> v + " px"));
    final vantage.config.IntOption barH = own(new vantage.config.IntOption("hud.effects.barHeight", "Bar thickness", "How thick the time bars are", 2, 1, 4, 1, v -> v + " px"), () -> !icons());
    final vantage.config.ColorOption warnColor = own(new vantage.config.ColorOption("hud.effects.warnColor", "Ending colour", "The colour of the time when it is nearly over", Theme.BAD, false));

    static final int ROW = 16, ICON = 18;
    private int W = 124;

    private boolean icons() { return style.i() == 0; }

    @Override protected boolean panelled() { return icons() ? behind.on() : super.panelled(); }

    @Override public boolean matters(vantage.config.Option<?> o) { return !(o == background && icons()) && super.matters(o); }

    /** Whether the game's own icons are left out right now. Never throws: it's asked from the game's HUD. */
    public boolean replacesIcons() {
        try {
            return hideGame.on() && enabled.on() && listed() && !Hud.hidden && !vantage.remote.Hub.blockedAll() && visibleNow();
        } catch (Throwable t) {
            return false;
        }
    }

    private int row() { return icons() ? ICON + 4 + spacing.i() : (bars.on() ? ROW - 2 + barH.i() : 11) + spacing.i(); }

    private record Line(net.minecraft.resources.Identifier icon, String name, String time, int color, float left, boolean ending, int ticks) {}

    /** What each effect's bar empties from: how long it was when you got it, and what was left when last looked at. */
    private final java.util.Map<String, int[]> full = new java.util.HashMap<>();

    /** The time a bar empties from. A time that goes up is a new effect, and so is one of another strength. */
    static int full(java.util.Map<String, int[]> full, String key, int amp, int left) {
        int[] was = full.get(key);
        if (was == null || left > was[1] || amp != was[2]) full.put(key, was = new int[]{left, left, amp});
        was[1] = left;
        return was[0];
    }

    PotionEffects() {
        super("effects", "Potion effects", "Your active effects with their level and time left", false, 2, -6, 40, true, 0);
    }

    @Override public Theme.Icon icon() { return Theme.Icon.POTION; }

    private int iconsWidth(Font f, List<Line> ls) {
        int w = 0;
        for (Line l : ls) w = Math.max(w, Math.max(Theme.width(f, l.name()), showTime.on() ? Theme.width(f, Steady.room(l.time(), 2)) : 0));
        return w + 5 + ICON + (behind.on() ? 10 : 0);
    }

    private int tall(int n) { return icons() ? Math.max(1, n) * row() - 4 - spacing.i() + (behind.on() ? 8 : 0) : 6 + row() * Math.max(1, n); }

    @Override public int width(Font f) {
        if (icons()) return iconsWidth(f, lines(inMenu()));
        W = width.i();
        return W;
    }

    @Override public int height(Font f) { return tall(lines(inMenu()).size()); }

    /** In the middle of the screen the first one stays put, and more go under it. */
    @Override protected int centredHeight(Font f) { return tall(Math.min(3, maxShown.i())) + padY() * 2; }

    @Override public boolean active() {
        var pl = Minecraft.getInstance().player;
        return pl != null && !pl.getActiveEffects().isEmpty() && !lines(false).isEmpty();
    }

    private static final String[] ROMAN = {"", " II", " III", " IV", " V", " VI", " VII", " VIII", " IX", " X"};

    private List<Line> lines(boolean preview) {
        List<Line> out = new ArrayList<>();
        var pl = Minecraft.getInstance().player;
        if (preview || pl == null) {
            out.add(new Line(iconOf(net.minecraft.resources.Identifier.withDefaultNamespace("speed")), showLevel.on() ? "Speed II" : "Speed", time(1800), 0xFF33EBFF, 0.5f, false, 1800));
            out.add(new Line(iconOf(net.minecraft.resources.Identifier.withDefaultNamespace("strength")), showLevel.on() ? "Strength II" : "Strength", time(900), 0xFFFFC700, 0.25f, false, 900));
            out.add(new Line(iconOf(net.minecraft.resources.Identifier.withDefaultNamespace("fire_resistance")), "Fire Resistance", time(5040), 0xFFFF9900, 0.85f, false, 5040));
            return finish(out);
        }
        full.keySet().removeIf(k -> pl.getActiveEffects().stream().noneMatch(e -> e.getEffect().value().getDescriptionId().equals(k)));
        for (MobEffectInstance e : pl.getActiveEffects()) {
            String key = e.getEffect().value().getDescriptionId();
            String name = e.getEffect().value().getDisplayName().getString();
            int amp = e.getAmplifier();
            if (showLevel.on()) name += amp > 0 && amp < ROMAN.length ? ROMAN[amp] : amp > 0 ? " " + (amp + 1) : "";
            boolean good = e.getEffect().value().isBeneficial();
            if (filter.i() == 1 && !good || filter.i() == 2 && good) continue;
            boolean infinite = e.isInfiniteDuration();
            if (infinite && hideInfinite.on()) continue;
            int d = e.getDuration();
            int max = full(full, key, amp, d);
            String time = infinite ? "∞" : time(d);
            out.add(new Line(e.getEffect().unwrapKey().map(k -> iconOf(k.identifier())).orElse(null), name, time, 0xFF000000 | e.getEffect().value().getColor(), infinite ? 1f : d / (float) Math.max(1, max), !infinite && d < warnAt.i() * 20, infinite ? Integer.MAX_VALUE : d));
        }
        return finish(out);
    }

    private static final java.util.Map<net.minecraft.resources.Identifier, net.minecraft.resources.Identifier> ICONS = new java.util.HashMap<>();

    /** The game's own icon for an effect (or the resource pack's). */
    private static net.minecraft.resources.Identifier iconOf(net.minecraft.resources.Identifier effect) {
        return ICONS.computeIfAbsent(effect, e -> net.minecraft.resources.Identifier.fromNamespaceAndPath(e.getNamespace(), "textures/mob_effect/" + e.getPath() + ".png"));
    }

    private String time(int ticks) { return icons() ? minutes(ticks) : Theme.clock(ticks * 50L); }

    /** 05:46, or 1:05:46 from an hour up. */
    static String minutes(int ticks) {
        int s = ticks / 20;
        return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format("%02d:%02d", s / 60, s % 60);
    }

    private List<Line> finish(List<Line> out) {
        switch (sort.i()) {
            case 1 -> out.sort(java.util.Comparator.comparingInt(Line::ticks));
            case 2 -> out.sort(java.util.Comparator.comparingInt(Line::ticks).reversed());
            case 3 -> out.sort(java.util.Comparator.comparing(Line::name));
            default -> {}
        }
        return out.size() > maxShown.i() ? new ArrayList<>(out.subList(0, maxShown.i())) : out;
    }

    @Override public void draw(Gfx g, Font f, boolean p) {
        List<Line> ls = lines(p);
        if (icons()) { drawIcons(g, f, ls); return; }
        W = width.i();
        int h = 6 + row() * Math.max(1, ls.size());
        panel(g, W, h, false);
        int y = 4;
        boolean on = (System.currentTimeMillis() / 400) % 2 == 0;
        for (Line l : ls) {
            int left = dots.on() ? 15 : 6;
            if (dots.on()) Theme.statusDot(g, 8, y + 4, Theme.mix(l.color(), 0xFFFFFFFF, 0.15f));
            int tw = showTime.on() ? Theme.width(f, l.time()) : 0;
            text(g, f, Theme.fit(f, l.name(), W - left - 7 - tw - 4), left, y, effectColours.on() ? Theme.mix(l.color(), 0xFFFFFFFF, 0.25f) : Theme.TEXT);
            boolean warnNow = blink.on() && l.ending();
            if (showTime.on() && (!warnNow || on)) right(g, f, l.time(), W - 5, y, warnNow ? warnColor.argb() : labelCol());
            if (bars.on()) {
                Theme.pill(g, left, y + 10, W - left - 5, barH.i(), 0x30FFFFFF);
                Theme.pill(g, left, y + 10, Math.max(2, Math.round((W - left - 5) * l.left())), barH.i(), l.color());
            }
            y += row();
        }
    }

    private void drawIcons(Gfx g, Font f, List<Line> ls) {
        int w = iconsWidth(f, ls), pad = behind.on() ? 5 : 0, y = behind.on() ? 4 : 0;
        panel(g, w, tall(ls.size()), false);
        boolean right = side.i() == 2 || side.i() == 0 && anchor.i() % 3 == 2, on = (System.currentTimeMillis() / 400) % 2 == 0;
        int edge = right ? w - pad - ICON - 5 : pad + ICON + 5;
        for (Line l : ls) {
            if (l.icon() != null) g.blit(l.icon(), right ? w - pad - ICON : pad, y, ICON, ICON, 0, 0, ICON, ICON, ICON, ICON, 0xFFFFFFFF);
            int name = effectColours.on() ? Theme.mix(l.color(), 0xFFFFFFFF, 0.25f) : Theme.TEXT;
            boolean warnNow = blink.on() && l.ending();
            word(g, f, l.name(), edge, showTime.on() ? y : y + 5, right, name);
            if (showTime.on() && (!warnNow || on)) word(g, f, l.time(), edge, y + 10, right, warnNow ? warnColor.argb() : labelCol());
            y += row();
        }
    }

    private void word(Gfx g, Font f, String s, int edge, int y, boolean right, int color) {
        if (right) right(g, f, s, edge, y, color);
        else text(g, f, s, edge, y, color);
    }
}
