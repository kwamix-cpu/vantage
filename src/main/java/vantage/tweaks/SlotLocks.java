package vantage.tweaks;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import vantage.compat.Gfx;
import vantage.compat.Mc;
import vantage.config.Extras.Slots;

import java.util.BitSet;

/** Inventory slots you locked: nothing in them can be moved or dropped by accident (idea from Favorita). */
public final class SlotLocks {
    private SlotLocks() {}

    private static final int LEFT_ALT = 342, OFFHAND = 40;
    private static String from;
    private static final BitSet LOCKED = new BitSet();

    public static boolean locked(int slot) {
        if (!Slots.ENABLED.on()) return false;
        String now = Slots.LOCKED.get();
        if (!now.equals(from)) {
            from = now;
            LOCKED.clear();
            for (String s : now.split(",")) {
                try { if (!s.isBlank()) LOCKED.set(Integer.parseInt(s.trim())); } catch (RuntimeException ignored) {}
            }
        }
        return slot >= 0 && LOCKED.get(slot);
    }

    private static boolean locked(Slot s) { return s != null && s.container instanceof Inventory && locked(s.getContainerSlot()); }

    private static void flip(int slot) {
        locked(slot);
        LOCKED.flip(slot);
        StringBuilder b = new StringBuilder();
        LOCKED.stream().forEach(i -> b.append(b.isEmpty() ? "" : ",").append(i));
        Slots.LOCKED.set(from = b.toString());
        vantage.combat.HitSounds.play(8, LOCKED.get(slot) ? 1.2f : 0.8f);
    }

    private static boolean stop() {
        if (Slots.SOUND.on()) vantage.combat.HitSounds.play(7, 0.7f);
        return true;
    }

    /** A click on a slot (or a hotbar key over it). True when the game shouldn't get it. action is the game's name for it. */
    public static boolean click(Slot slot, int button, String action, Iterable<Slot> all) {
        if (!Slots.ENABLED.on()) return false;
        if (slot != null && slot.container instanceof Inventory && Mc.keyDown(LEFT_ALT) && action.startsWith("PICKUP")) {
            flip(slot.getContainerSlot());
            return true;
        }
        if (locked(slot)) return stop();
        if (action.equals("SWAP") && locked(button)) return stop();
        if (action.equals("PICKUP_ALL")) { // a double click gathers the same item from everywhere
            var held = Minecraft.getInstance().player.containerMenu.getCarried();
            for (Slot s : all) if (locked(s) && s.getItem().is(held.getItem())) return stop();
        }
        return false;
    }

    /** Before the game reads its keys: dropping or swapping a locked hotbar item does nothing. */
    static void tick(Minecraft mc) {
        if (!Slots.ENABLED.on() || mc.player == null || Mc.screen() != null) return;
        boolean held = locked(mc.player.getInventory().getSelectedSlot());
        if (held) while (mc.options.keyDrop.consumeClick()) stop();
        if (held || locked(OFFHAND)) while (mc.options.keySwapOffhand.consumeClick()) stop();
    }

    /** The mark on a locked slot. */
    public static void draw(Gfx g, Slot s) {
        if (!locked(s)) return;
        int c = Slots.COLOR.argb(), x = s.x, y = s.y;
        g.outline(x, y, 16, 16, vantage.ui.Theme.alpha(c, 0x90));
        g.fill(x + 1, y + 3, x + 6, y + 7, c);
        g.fill(x + 2, y + 1, x + 5, y + 2, c);
        g.fill(x + 1, y + 2, x + 2, y + 3, c);
        g.fill(x + 5, y + 2, x + 6, y + 3, c);
    }
}
