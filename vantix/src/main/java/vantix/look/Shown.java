package vantix.look;

import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.client.gui.components.toasts.RecipeToast;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.EnchantingTableBlockEntity;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import vantix.config.BoolOption;
import vantix.config.Looks;

import java.util.IdentityHashMap;
import java.util.Map;

/** Answers for the drawing code whether something is switched off. What isn't drawn isn't got ready either. */
public final class Shown {
    private Shown() {}

    public static boolean entity(Entity e) {
        if (e instanceof ItemFrame) return Looks.Things.FRAMES.on();
        if (e instanceof ArmorStand) return Looks.Things.STANDS.on();
        return !(e instanceof Painting) || Looks.Things.PAINTINGS.on();
    }

    public static boolean blockEntity(BlockEntity b) {
        if (b instanceof PistonMovingBlockEntity) return Looks.Things.PISTONS.on();
        if (b instanceof BeaconBlockEntity) return Looks.Things.BEAMS.on();
        return !(b instanceof EnchantingTableBlockEntity) || Looks.Things.BOOKS.on();
    }

    private static final Map<ParticleType<?>, BoolOption> KINDS = new IdentityHashMap<>();

    public static boolean particle(ParticleType<?> kind) {
        if (!Looks.Particles.ALL.on()) return false;
        if (KINDS.isEmpty()) BuiltInRegistries.PARTICLE_TYPE.entrySet()
                .forEach(e -> KINDS.put(e.getValue(), Looks.Particles.KINDS.get(e.getKey().identifier().toString())));
        BoolOption o = KINDS.get(kind);
        return o == null || o.on();
    }

    /** Rockets change their sparks right after making them, so there have to be some or none from the start. */
    public static boolean sparks() { return particle(ParticleTypes.FIREWORK); }

    public static boolean toast(Toast t) {
        if (!Looks.Screen.TOASTS.on()) return false;
        if (t instanceof AdvancementToast) return Looks.Screen.ADVANCEMENTS.on();
        if (t instanceof RecipeToast) return Looks.Screen.RECIPES.on();
        if (t instanceof SystemToast) return Looks.Screen.SYSTEM.on();
        return !(t instanceof TutorialToast) || Looks.Screen.TUTORIAL.on();
    }
}
