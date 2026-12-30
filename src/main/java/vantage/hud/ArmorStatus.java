package vantage.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import vantage.config.BoolOption;
import vantage.config.ChoiceOption;
import vantage.config.IntOption;
import vantage.ui.Theme;
import vantage.compat.Gfx;

import java.util.ArrayList;
import java.util.List;

/** Your armour (and held item) with how much durability each piece has left, red below a warning level. */
public final class ArmorStatus extends HudModule {
    final IntOption warn = own(new IntOption("hud.armor.warn", "Damage warning", "Below this much durability a piece turns red and pulses", 25, 5, 60, 5, v -> v + "%"));
    final BoolOption held = own(new BoolOption("hud.armor.held", "Held item", "Also show the item in your main hand when it can break", true));
    final BoolOption percent = own(new BoolOption("hud.armor.asPercent", "Show percent", "Write the durability left as a percentage (off: the number of uses)", false));
    // 1.3.13
    final BoolOption offhand = own(new BoolOption("hud.armor.offhand", "Off-hand item", "Also show your off-hand item (a shield, a totem...)", false));
    final ChoiceOption layout = own(new ChoiceOption("hud.armor.layout", "Layout", "A column of rows, or the pieces side by side", 0, "Vertical", "Horizontal"));
    final ChoiceOption order = own(new ChoiceOption("hud.armor.order", "Order", "Which piece comes first", 0, "Helmet first", "Boots first"));
    final BoolOption bars = own(new BoolOption("hud.armor.bars", "Durability bars", "A bar under each piece that empties as it wears down", true), () -> !clean());
    final BoolOption numbers = own(new BoolOption("hud.armor.numbers", "Durability text", "The percentage or uses left, written next to each piece", true));
    final BoolOption pulse = own(new BoolOption("hud.armor.pulse", "Pulse when low", "A piece under the warning level blinks", true));
    final BoolOption hideFull = own(new BoolOption("hud.armor.hideFull", "Hide undamaged pieces", "Only show pieces that have taken damage", false));

    // 1.3.14
    final vantage.config.IntOption spacing = own(new vantage.config.IntOption("hud.armor.spacing", "Extra spacing", "Extra room between pieces", 0, 0, 10, 1, v -> v + " px"));
    final vantage.config.ColorOption lowColor = own(new vantage.config.ColorOption("hud.armor.lowColor", "Low colour", "A piece under the warning level", Theme.BAD, false));
    final vantage.config.ColorOption midColor = own(new vantage.config.ColorOption("hud.armor.midColor", "Half worn colour", "A piece under half its durability", Theme.WARN, false));
    final vantage.config.BoolOption textByWear = own(new vantage.config.BoolOption("hud.armor.textByWear", "Colour the text", "The durability text takes the colour of its bar", false), () -> !clean());
    final vantage.config.BoolOption onlyLow = own(new vantage.config.BoolOption("hud.armor.onlyLow", "Only when low", "Only show pieces under the warning level", false));
    final vantage.config.BoolOption onlyArmour = own(new vantage.config.BoolOption("hud.armor.pieces", "Armour pieces", "Your helmet, chestplate, leggings and boots", true));

    // 1.3.14-beta.7: where it sits, how it looks, counts and warnings, after uku's Armor HUD (MIT, uku); written for Vantage
    final ChoiceOption place = own(new ChoiceOption("hud.armor.place", "Position", "Where you drag it, or fixed to the hotbar at any window size", 0, "Free", "Left of hotbar", "Right of hotbar", "Above hotbar"));
    final ChoiceOption style = own(new ChoiceOption("hud.armor.look", "Style", "Only the items with a number beside each, one panel with bars, or slots like the hotbar's", 0, "Clean", "Panel", "Hotbar slots"));
    final BoolOption outOf = own(new BoolOption("hud.armor.outOf", "Show uses out of the most", "Write 312/363 when Show percent is off", false));
    final BoolOption arrows = own(new BoolOption("hud.armor.arrows", "Arrow count", "How many arrows you carry, while you hold a bow or crossbow", false));
    final BoolOption totems = own(new BoolOption("hud.armor.totems", "Totem count", "How many totems of undying you carry", false));
    final BoolOption warnText = own(new BoolOption("hud.armor.warnText", "Low armour message", "Write which piece is about to break when it drops under the warning level", true));
    final BoolOption warnSound = own(new BoolOption("hud.armor.warnSound", "Low armour sound", "Play a sound when a piece drops under the warning level", false));

    // 1.3.14-beta.24
    final ChoiceOption side = own(new ChoiceOption("hud.armor.textSide", "Durability side", "Which side of the pieces the durability text and bars are on", 0, "Left", "Right"),
            () -> !horizontal() && !slots() && (numbers.on() || !clean() && bars.on()));
    // 1.3.14-beta.25: the Clean style
    final BoolOption itemBar = own(new BoolOption("hud.armor.itemBar", "Bar on the item", "The game's own little durability bar on each piece", true), this::clean);
    final BoolOption wearColours = own(new BoolOption("hud.armor.wear", "Colour by wear", "Green while it's nearly new, then white, yellow and red", true), () -> clean() && numbers.on());

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    static final int ROW = 18, W = 92, COL = 30;
    private ItemStack[] sample;

    ArmorStatus() {
        super("armor", "Armour status", "Your armour's durability, so you know when a piece is about to break", false, 7, 149, -6, true, 0);
    }

    @Override public Theme.Icon icon() { return Theme.Icon.SHIELD; }

    private boolean horizontal() { return layout.i() == 1; }

    /** How many pieces are drawn. An empty slot isn't, so it takes no room either. */
    private int count() { return Math.max(1, items(inMenu()).size()); }

    private boolean clean() { return style.i() == 0; }

    private boolean slots() { return style.i() == 2; }

    /** The slots are always there, whatever Background says. */
    @Override protected boolean cornered() { return slots() || super.cornered(); }

    /** One thing in the list: an item, and how many you carry when that's what matters (arrows, totems), else -1. */
    private record Piece(ItemStack stack, int count) {
        boolean wears() { return count < 0 && stack.isDamageableItem() && stack.getMaxDamage() > 0; }

        float left() { return (stack.getMaxDamage() - stack.getDamageValue()) / (float) stack.getMaxDamage(); }
    }

    private int row() { return ROW + spacing.i(); }

    private int col() { return COL + spacing.i(); }

    @Override public int width(Font f) {
        if (slots()) return horizontal() ? count() * (20 + spacing.i()) + 2 - spacing.i() : 22;
        if (clean() && !horizontal()) return cleanWidth(f, items(inMenu())) + edge() * 2;
        return horizontal() ? 4 + col() * count() : numbers.on() || bars.on() ? W : 26;
    }

    @Override public int height(Font f) {
        if (slots()) return horizontal() ? 22 : count() * (20 + spacing.i()) + 2 - spacing.i();
        if (clean() && !horizontal()) return cleanHeight(count()) + edge() * 2;
        return horizontal() ? 6 + 16 + (numbers.on() ? 9 : 0) + (bars.on() && !clean() ? 4 : 0) : 6 + row() * count();
    }

    // ------------------------------------------------------------------ fixed to the hotbar

    @Override boolean autoPlaced() { return place.i() == 0 && super.autoPlaced(); }

    @Override public Box bounds(Font f, int sw, int sh) {
        Box b = super.bounds(f, sw, sh);
        if (place.i() == 0) return b;
        var pl = Minecraft.getInstance().player;
        boolean rightHanded = pl == null || pl.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
        int off = pl != null && !pl.getOffhandItem().isEmpty() ? 29 : 0;
        return switch (place.i()) {
            case 1 -> new Box(sw / 2 - 91 - 4 - (rightHanded ? off : 0) - b.w(), sh - b.h(), b.w(), b.h());
            case 2 -> new Box(sw / 2 + 91 + 4 + (rightHanded ? 0 : off), sh - b.h(), b.w(), b.h());
            default -> new Box(sw / 2 - b.w() / 2, sh - 62 - b.h(), b.w(), b.h());
        };
    }

    /** Dragging it in the editor lets go of the hotbar. */
    @Override public void moveTo(int x, int y, Font f, int sw, int sh) {
        place.set(0);
        super.moveTo(x, y, f, sw, sh);
    }

    @Override public void resetLayout() {
        super.resetLayout();
        vantage.remote.DefaultProfile.reset(place);
    }

    // ------------------------------------------------------------------ about to break

    private final boolean[] wasLow = new boolean[4];

    private void warnWhenLow() {
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        for (int i = 0; i < 4; i++) {
            Piece p = new Piece(mc.player.getItemBySlot(SLOTS[i]), -1);
            boolean low = p.wears() && p.left() * 100 < warn.i();
            if (low && !wasLow[i]) {
                if (warnText.on()) vantage.compat.Mc.title(net.minecraft.network.chat.Component.empty(),
                        net.minecraft.network.chat.Component.literal(p.stack.getHoverName().getString() + " is at " + Math.round(p.left() * 100) + "%").withColor(lowColor.argb() & 0xFFFFFF));
                if (warnSound.on()) mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.ITEM_BREAK, 1.2f));
            }
            wasLow[i] = low;
        }
    }

    private static int carried(java.util.function.Predicate<ItemStack> what) {
        var inv = Minecraft.getInstance().player.getInventory();
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (what.test(inv.getItem(i))) n += inv.getItem(i).getCount();
        return n;
    }

    @Override public boolean active() {
        var pl = Minecraft.getInstance().player;
        if (pl == null) return false;
        return !items(false).isEmpty();
    }

    private ItemStack[] samples() {
        if (sample == null) {
            ItemStack[] s = {new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE), new ItemStack(Items.DIAMOND_LEGGINGS),
                    new ItemStack(Items.DIAMOND_BOOTS), new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.SHIELD)};
            float[] left = {0.92f, 0.71f, 0.18f, 0.55f, 0.84f, 1f};
            for (int i = 0; i < s.length; i++) s[i].setDamageValue(Math.round(s[i].getMaxDamage() * (1 - left[i])));
            sample = s;
        }
        return sample;
    }

    private List<Piece> items(boolean p) {
        List<Piece> pieces = new ArrayList<>();
        for (ItemStack s : worn(p)) pieces.add(new Piece(s, -1));
        var pl = Minecraft.getInstance().player;
        boolean sample = p || pl == null;
        boolean bow = !sample && (pl.getMainHandItem().getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem
                || pl.getOffhandItem().getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem);
        if (arrows.on() && (sample || bow)) pieces.add(new Piece(new ItemStack(Items.ARROW), sample ? 64 : carried(s -> s.is(net.minecraft.tags.ItemTags.ARROWS))));
        int totem = !totems.on() ? 0 : sample ? 3 : carried(s -> s.is(Items.TOTEM_OF_UNDYING));
        if (totem > 0) pieces.add(new Piece(new ItemStack(Items.TOTEM_OF_UNDYING), totem));
        return pieces;
    }

    private List<ItemStack> worn(boolean p) {
        List<ItemStack> out = new ArrayList<>();
        var pl = Minecraft.getInstance().player;
        if (p || pl == null) {
            ItemStack[] s = samples();
            for (int i = 0; i < 4; i++) out.add(s[i]);
            if (held.on() && !clean()) out.add(s[4]);
            if (offhand.on()) out.add(s[5]);
        } else {
            for (int i = 0; i < 4; i++) out.add(pl.getItemBySlot(SLOTS[i]));
            if (held.on() && !clean() && pl.getMainHandItem().isDamageableItem()) out.add(pl.getMainHandItem());
            if (offhand.on()) out.add(pl.getOffhandItem());
        }
        if (order.i() == 1) {
            List<ItemStack> armour = new ArrayList<>(out.subList(0, 4));
            java.util.Collections.reverse(armour);
            for (int i = 0; i < 4; i++) out.set(i, armour.get(i));
        }
        if (!onlyArmour.on()) for (int i = 0; i < 4; i++) out.set(i, ItemStack.EMPTY);
        if (held.on() && clean()) out.add(0, p || pl == null ? samples()[4] : pl.getMainHandItem());   // above the armour, whatever it is
        if (onlyLow.on()) out.removeIf(s -> s == null || !s.isDamageableItem() || s.getMaxDamage() <= 0 || (s.getMaxDamage() - s.getDamageValue()) * 100f / s.getMaxDamage() >= warn.i());
        out.removeIf(s -> s == null || s.isEmpty() || (hideFull.on() && s.isDamageableItem() && s.getDamageValue() == 0));
        return out;
    }

    @Override public void draw(Gfx g, Font f, boolean p) {
        List<Piece> items = items(p);
        if (!p) warnWhenLow();
        boolean phase = (System.currentTimeMillis() / 400) % 2 == 0;
        int lowText = pulse.on() ? (phase ? lowColor.argb() : Theme.TEXT) : lowColor.argb();
        if (slots()) {
            drawSlots(g, f, items, lowText);
            return;
        }
        if (clean() && !horizontal()) {
            drawClean(g, f, items, lowText);
            return;
        }
        if (horizontal()) {
            int w = 4 + col() * Math.max(1, items.size());
            panel(g, w, height(f), false);
            int x = 2;
            for (Piece piece : items) {
                ItemStack s = piece.stack;
                g.item(s, x + (col() - 16) / 2, 3);
                if (clean() && itemBar.on()) itemBar(g, piece, x + (col() - 16) / 2, 3);
                int y = 20;
                if (piece.count >= 0 || !piece.wears() && s.getCount() > 1) small(g, f, "x" + Math.max(piece.count, s.getCount()), x + col() / 2f, y, 0.75f, piece.count == 0 ? lowText : Theme.TEXT);
                if (piece.wears()) {
                    float frac = piece.left();
                    boolean low = frac * 100 < warn.i();
                    int col = low ? lowColor.argb() : frac < 0.5f ? midColor.argb() : highlight();
                    if (numbers.on()) {
                        small(g, f, durability(s, frac), x + col() / 2f, y, 0.75f, clean() ? wearColour(frac, lowText) : low ? lowText : textByWear.on() ? col : Theme.TEXT);
                        y += 9;
                    }
                    if (bars.on() && !clean()) {
                        Theme.pill(g, x + 3, y, col() - 6, 2, 0x40FFFFFF);
                        Theme.pill(g, x + 3, y, Math.max(2, Math.round((col() - 6) * frac)), 2, col);
                    }
                }
                x += col();
            }
            return;
        }
        int w = width(f);
        int h = 6 + row() * Math.max(1, items.size());
        panel(g, w, h, false);
        boolean left = side.i() == 0 && (numbers.on() || bars.on());
        int y = 3, bw = w - 30, bx = left ? 6 : 24;
        for (Piece piece : items) {
            ItemStack s = piece.stack;
            g.item(s, left ? w - 20 : 4, y + 1);
            if (piece.wears()) {
                float frac = piece.left();
                boolean low = frac * 100 < warn.i();
                int col = low ? lowColor.argb() : frac < 0.5f ? midColor.argb() : highlight();
                String t = durability(s, frac);
                if (numbers.on()) text(g, f, t, left ? bx + bw - Theme.width(f, t) : bx, bars.on() ? y + 1 : y + 5, low ? lowText : textByWear.on() ? col : Theme.TEXT);
                if (bars.on()) {
                    int by = numbers.on() ? y + 11 : y + 7;
                    Theme.pill(g, bx, by, bw, 3, 0x40FFFFFF);
                    int fw = Math.max(3, Math.round(bw * frac));
                    // it empties away from the piece, whichever side it's on
                    int fx = left ? bx + bw - fw : bx, end = Theme.shade(col, Theme.ACCENT2, 0.6f);
                    if (low) Theme.pill(g, fx, by, fw, 3, col);
                    else Theme.gradientPill(g, fx, by, fw, 3, left ? end : col, left ? col : end);
                }
            } else if (numbers.on() || bars.on()) {
                String t = piece.count >= 0 ? "x" + piece.count : s.getCount() > 1 ? "x" + s.getCount() : "\u221e";
                text(g, f, t, left ? bx + bw - Theme.width(f, t) : bx, y + 5, piece.count == 0 ? lowText : labelCol());
            }
            y += row();
        }
    }

    // ------------------------------------------------------------------ the Clean style

    /** Room around it, for when it has a background. */
    private int edge() { return panelled() ? 3 : 0; }

    private int cleanHeight(int n) { return n * row() - 2 - spacing.i(); }

    private int cleanWidth(Font f, List<Piece> items) {
        int w = 0;
        if (numbers.on()) for (Piece p : items) if (p.wears()) w = Math.max(w, Theme.width(f, room(p.stack)) + 3);
        return w + 16;
    }

    /** Only the pieces, a number right beside each and the game's little bar on it, like Lunar's armour status. */
    private void drawClean(Gfx g, Font f, List<Piece> items, int lowText) {
        int e = edge(), w = cleanWidth(f, items), y = e;
        panel(g, w + e * 2, cleanHeight(Math.max(1, items.size())) + e * 2, false);
        boolean left = side.i() == 0;
        int ix = left ? e + w - 16 : e;
        for (Piece p : items) {
            g.item(p.stack, ix, y);
            if (p.wears()) {
                if (itemBar.on()) itemBar(g, p, ix, y);
                if (numbers.on()) {
                    String t = durability(p.stack, p.left());
                    text(g, f, t, left ? ix - 3 - Theme.width(f, t) : ix + 19, y + 4, wearColour(p.left(), lowText));
                }
            } else {
                int n = p.count >= 0 ? p.count : p.stack.getCount();
                if (n != 1 || p.count >= 0) {
                    String t = String.valueOf(n);
                    text(g, f, t, ix + 17 - Theme.width(f, t), y + 9, p.count == 0 ? lowText : 0xFFFFFFFF);
                }
            }
            y += row();
        }
    }

    private int wearColour(float left, int lowText) {
        if (left * 100 < warn.i()) return lowText;
        if (!wearColours.on()) return highlight();
        return left >= 0.88f ? Theme.GOOD : left < 0.5f ? midColor.argb() : 0xFFFFFFFF;
    }

    /** The durability bar an item has in the inventory. */
    private void itemBar(Gfx g, Piece p, int x, int y) {
        if (!p.wears() || !p.stack.isBarVisible()) return;
        g.fill(x + 2, y + 13, x + 15, y + 15, 0xFF000000);
        g.fill(x + 2, y + 13, x + 2 + p.stack.getBarWidth(), y + 14, 0xFF000000 | p.stack.getBarColor());
    }

    /** A row or column of slots like the hotbar's, with the bar and the text inside each. */
    private void drawSlots(Gfx g, Font f, List<Piece> items, int lowText) {
        int step = 20 + spacing.i(), i = 0;
        for (Piece piece : items) {
            int x = 1 + (horizontal() ? i * step : 0), y = 1 + (horizontal() ? 0 : i * step);
            i++;
            boolean wears = piece.wears(), low = wears && piece.left() * 100 < warn.i();
            Theme.frame(g, x - 1, y - 1, 22, 22, Theme.tint(bgColor.get(), Math.round(opacity.i() * 2.55f)), low ? lowText : border.on() ? borderColor.argb() : Theme.BORDER_HOT);
            g.item(piece.stack, x + 2, y + (wears && numbers.on() ? 0 : 2));
            if (!wears) {
                int n = piece.count >= 0 ? piece.count : piece.stack.getCount();
                if (n != 1 || piece.count >= 0) small(g, f, String.valueOf(n), x + 14, y + 13, 0.75f, piece.count == 0 ? lowText : Theme.TEXT);
                continue;
            }
            int col = low ? lowColor.argb() : piece.left() < 0.5f ? midColor.argb() : highlight();
            if (bars.on()) {
                Theme.pill(g, x + 2, y + 17, 16, 2, 0x60000000);
                Theme.pill(g, x + 2, y + 17, Math.max(2, Math.round(16 * piece.left())), 2, col);
            }
            if (numbers.on()) small(g, f, durability(piece.stack, piece.left()), x + 10, y + (bars.on() ? 11 : 14), 0.6f, low ? lowText : textByWear.on() ? col : Theme.TEXT);
        }
    }

    /** Centred text at part of its size. */
    private void small(Gfx g, Font f, String t, float cx, int y, float scale, int color) {
        g.push();
        g.translate(cx, y);
        g.scale(scale, scale);
        g.text(f, t, -Theme.width(f, t) / 2, 0, color, shadow.on());
        g.pop();
    }

    /** As wide as its number gets: with every use left. */
    private String room(ItemStack s) {
        int max = Steady.eights(s.getMaxDamage(), 1);
        return percent.on() ? "100%" : max + (outOf.on() ? "/" + s.getMaxDamage() : "");
    }

    private String durability(ItemStack s, float frac) {
        return percent.on() ? Math.round(frac * 100) + "%" : (s.getMaxDamage() - s.getDamageValue()) + (outOf.on() ? "/" + s.getMaxDamage() : "");
    }
}
