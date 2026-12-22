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
    final BoolOption percent = own(new BoolOption("hud.armor.percent", "Show percent", "Write the durability left as a percentage (off: the number of uses)", true));
    // 1.3.13
    final BoolOption offhand = own(new BoolOption("hud.armor.offhand", "Off-hand item", "Also show your off-hand item (a shield, a totem...)", false));
    final ChoiceOption layout = own(new ChoiceOption("hud.armor.layout", "Layout", "A column of rows, or the pieces side by side", 0, "Vertical", "Horizontal"));
    final ChoiceOption order = own(new ChoiceOption("hud.armor.order", "Order", "Which piece comes first", 0, "Helmet first", "Boots first"));
    final BoolOption bars = own(new BoolOption("hud.armor.bars", "Durability bars", "A bar under each piece that empties as it wears down", true));
    final BoolOption numbers = own(new BoolOption("hud.armor.numbers", "Durability text", "The percentage or uses left, written next to each piece", true));
    final BoolOption pulse = own(new BoolOption("hud.armor.pulse", "Pulse when low", "A piece under the warning level blinks", true));
    final BoolOption hideFull = own(new BoolOption("hud.armor.hideFull", "Hide undamaged pieces", "Only show pieces that have taken damage", false));

    // 1.3.14
    final vantage.config.IntOption spacing = own(new vantage.config.IntOption("hud.armor.spacing", "Extra spacing", "Extra room between pieces", 0, 0, 10, 1, v -> v + " px"));
    final vantage.config.ColorOption lowColor = own(new vantage.config.ColorOption("hud.armor.lowColor", "Low colour", "A piece under the warning level", Theme.BAD, false));
    final vantage.config.ColorOption midColor = own(new vantage.config.ColorOption("hud.armor.midColor", "Half worn colour", "A piece under half its durability", Theme.WARN, false));
    final vantage.config.BoolOption textByWear = own(new vantage.config.BoolOption("hud.armor.textByWear", "Colour the text", "The durability text takes the colour of its bar", false));
    final vantage.config.BoolOption onlyLow = own(new vantage.config.BoolOption("hud.armor.onlyLow", "Only when low", "Only show pieces under the warning level", false));
    final vantage.config.BoolOption onlyArmour = own(new vantage.config.BoolOption("hud.armor.pieces", "Armour pieces", "Your helmet, chestplate, leggings and boots", true));

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    static final int ROW = 18, W = 92, COL = 30;
    private ItemStack[] sample;

    ArmorStatus() {
        super("armor", "Armour status", "Your armour's durability, so you know when a piece is about to break", false, 5, -6, 0, true, 0);
    }

    @Override public Theme.Icon icon() { return Theme.Icon.SHIELD; }

    private boolean horizontal() { return layout.i() == 1; }

    private int count() { return 4 + (held.on() ? 1 : 0) + (offhand.on() ? 1 : 0); }

    private int row() { return ROW + spacing.i(); }

    private int col() { return COL + spacing.i(); }

    @Override public int width(Font f) { return horizontal() ? 4 + col() * count() : numbers.on() || bars.on() ? W : 26; }

    @Override public int height(Font f) { return horizontal() ? 6 + 16 + (numbers.on() ? 9 : 0) + (bars.on() ? 4 : 0) : 6 + row() * count(); }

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

    private List<ItemStack> items(boolean p) {
        List<ItemStack> out = new ArrayList<>();
        var pl = Minecraft.getInstance().player;
        if (p || pl == null) {
            ItemStack[] s = samples();
            for (int i = 0; i < 4; i++) out.add(s[i]);
            if (held.on()) out.add(s[4]);
            if (offhand.on()) out.add(s[5]);
        } else {
            for (int i = 0; i < 4; i++) out.add(pl.getItemBySlot(SLOTS[i]));
            if (held.on() && pl.getMainHandItem().isDamageableItem()) out.add(pl.getMainHandItem());
            if (offhand.on()) out.add(pl.getOffhandItem());
        }
        if (order.i() == 1) {
            List<ItemStack> armour = new ArrayList<>(out.subList(0, 4));
            java.util.Collections.reverse(armour);
            for (int i = 0; i < 4; i++) out.set(i, armour.get(i));
        }
        if (!onlyArmour.on()) for (int i = 0; i < 4; i++) out.set(i, ItemStack.EMPTY);
        if (onlyLow.on()) out.removeIf(s -> s == null || !s.isDamageableItem() || s.getMaxDamage() <= 0 || (s.getMaxDamage() - s.getDamageValue()) * 100f / s.getMaxDamage() >= warn.i());
        out.removeIf(s -> s == null || s.isEmpty() || (hideFull.on() && s.isDamageableItem() && s.getDamageValue() == 0));
        return out;
    }

    @Override public void draw(Gfx g, Font f, boolean p) {
        List<ItemStack> items = items(p);
        boolean phase = (System.currentTimeMillis() / 400) % 2 == 0;
        int lowText = pulse.on() ? (phase ? lowColor.argb() : Theme.TEXT) : lowColor.argb();
        if (horizontal()) {
            int w = 4 + col() * Math.max(1, items.size());
            panel(g, w, height(f), false);
            int x = 2;
            for (ItemStack s : items) {
                g.item(s, x + (col() - 16) / 2, 3);
                int y = 20;
                if (s.isDamageableItem() && s.getMaxDamage() > 0) {
                    float frac = (s.getMaxDamage() - s.getDamageValue()) / (float) s.getMaxDamage();
                    boolean low = frac * 100 < warn.i();
                    int col = low ? lowColor.argb() : frac < 0.5f ? midColor.argb() : highlight();
                    if (numbers.on()) {
                        g.push();
                        g.translate(x + col() / 2f, y);
                        g.scale(0.75f, 0.75f);
                        String t = durability(s, frac);
                        g.text(f, t, -Theme.width(f, t) / 2, 0, low ? lowText : textByWear.on() ? col : Theme.TEXT, shadow.on());
                        g.pop();
                        y += 9;
                    }
                    if (bars.on()) {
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
        int y = 3;
        for (ItemStack s : items) {
            g.item(s, 4, y + 1);
            int bx = 24, bw = w - bx - 6;
            if (s.isDamageableItem() && s.getMaxDamage() > 0) {
                int max = s.getMaxDamage(), left = max - s.getDamageValue();
                float frac = left / (float) max;
                boolean low = frac * 100 < warn.i();
                int col = low ? lowColor.argb() : frac < 0.5f ? midColor.argb() : highlight();
                if (numbers.on()) text(g, f, durability(s, frac), bx, bars.on() ? y + 1 : y + 5, low ? lowText : textByWear.on() ? col : Theme.TEXT);
                if (bars.on()) {
                    int by = numbers.on() ? y + 11 : y + 7;
                    Theme.pill(g, bx, by, bw, 3, 0x40FFFFFF);
                    int fw = Math.max(3, Math.round(bw * frac));
                    if (low) Theme.pill(g, bx, by, fw, 3, col);
                    else Theme.gradientPill(g, bx, by, fw, 3, col, Theme.mix(col, Theme.ACCENT2, 0.6f));
                }
            } else if (numbers.on() || bars.on()) {
                text(g, f, s.getCount() > 1 ? "x" + s.getCount() : "\u221e", bx, y + 5, labelCol());
            }
            y += row();
        }
    }

    private String durability(ItemStack s, float frac) {
        return percent.on() ? Math.round(frac * 100) + "%" : String.valueOf(s.getMaxDamage() - s.getDamageValue());
    }
}
