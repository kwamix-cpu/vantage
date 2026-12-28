package vantage.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * How much damage one of your melee hits does, worked out on your side the way the game does it: your attack damage
 * (weapon and Strength) and Sharpness, scaled by attack charge, crits, mace fall damage, then their armour, armour
 * toughness and Protection. The client never hears the exact number, so this is an estimate: it can't see Resistance
 * on them, and a hit inside their hurt cooldown counts in full.
 *
 * <p>The idea of tracking damage dealt and taken per fight (and counting absorption in damage taken) comes from
 * Lounmala's Damage Statistics mod; the formulas here are written fresh from vanilla's combat rules.
 */
public final class DamageEstimate {
    private DamageEstimate() {}

    /** The damage this hit should do, in half-hearts, or -1 if it can't be worked out. */
    public static double hit(Player me, LivingEntity target, float charge, boolean crit) {
        try {
            ItemStack hand = me.getMainHandItem();
            double base = attackDamage(me, hand);
            int sharp = level(hand, Enchantments.SHARPNESS);
            double ench = sharp > 0 ? 0.5 * sharp + 0.5 : 0;

            double dmg = base * (0.2 + charge * charge * 0.8);
            ench *= charge;
            if ("minecraft:mace".equals(String.valueOf(BuiltInRegistries.ITEM.getKey(hand.getItem()))) && me.fallDistance > 1.5) {
                double f = me.fallDistance;
                dmg += (f <= 3 ? 4 * f : f <= 8 ? 12 + 2 * (f - 3) : 22 + (f - 8)) + 0.5 * level(hand, Enchantments.DENSITY) * f;
            }
            if (crit) dmg *= 1.5;   // the fall counts too
            dmg += ench;

            // armour and toughness
            double armour = target.getAttributeValue(Attributes.ARMOR);
            double tough = target.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
            double cut = Math.max(armour * 0.2, Math.min(20, armour - dmg / (2 + tough / 4)));
            dmg *= 1 - cut / 25 * Math.max(0, 1 - 0.15 * level(hand, Enchantments.BREACH));

            // Protection on their armour: 1 point a level, capped at 20 (80%)
            int prot = 0;
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                prot += level(target.getItemBySlot(slot), Enchantments.PROTECTION);
            }
            dmg *= 1 - Math.min(20, prot) / 25.0;
            return Math.max(0, dmg);
        } catch (Throwable t) {
            return -1;
        }
    }

    /**
     * Your attack damage with this in your hand and your effects. The server never sends that number (the game's own copy
     * stays at 1, a bare fist), so it's added up here the way the server does.
     */
    private static double attackDamage(Player me, ItemStack hand) {
        List<AttributeModifier> all = new ArrayList<>();
        BiConsumer<Holder<Attribute>, AttributeModifier> add = (what, m) -> { if (what.is(Attributes.ATTACK_DAMAGE)) all.add(m); };
        hand.forEachModifier(EquipmentSlot.MAINHAND, add);
        me.getActiveEffects().forEach(e -> e.getEffect().value().createModifiers(e.getAmplifier(), add));
        return total(me.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), all);
    }

    /** What the game makes of a number and what changes it. */
    static double total(double base, List<AttributeModifier> all) {
        for (AttributeModifier m : all) if (m.operation() == AttributeModifier.Operation.ADD_VALUE) base += m.amount();
        double out = base;
        for (AttributeModifier m : all) if (m.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE) out += base * m.amount();
        for (AttributeModifier m : all) if (m.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL) out *= 1 + m.amount();
        return Math.max(0, out);
    }

    /** Whether you're holding a sword (sweep hits need one). */
    public static boolean holdingSword(Player me) {
        try {
            return String.valueOf(BuiltInRegistries.ITEM.getKey(me.getMainHandItem().getItem())).endsWith("_sword");
        } catch (Throwable t) {
            return false;
        }
    }

    private static int level(ItemStack st, ResourceKey<Enchantment> key) {
        if (st == null || st.isEmpty()) return 0;
        try {
            for (var e : st.getEnchantments().entrySet()) if (e.getKey().is(key)) return e.getIntValue();
        } catch (Throwable ignored) {
        }
        return 0;
    }
}
