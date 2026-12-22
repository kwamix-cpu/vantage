package vantix.speed;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.shapes.CollisionContext;
import vantix.compat.Names;

import java.lang.reflect.Method;
import java.util.Arrays;

/**
 * Which classes have their own version of a method. Where a block or a mob keeps the game's empty one there's nothing to
 * call, and other mods' blocks and mobs are told apart the same way.
 */
public final class Overrides {
    private Overrides() {}

    private static final Class<?>[] INSIDE = {BlockState.class, Level.class, BlockPos.class, Entity.class, InsideBlockEffectApplier.class, boolean.class};
    /** The game changes the method's name when it's put together, but only one has these parameters. */
    private static final String INSIDE_NAME = Arrays.stream(BlockBehaviour.class.getDeclaredMethods())
            .filter(m -> m.getReturnType() == void.class && Arrays.equals(m.getParameterTypes(), INSIDE)).map(Method::getName).findFirst().orElse(null);

    private static final ClassValue<Boolean> REACTS = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> c) { return INSIDE_NAME == null || has(c, BlockBehaviour.class, INSIDE_NAME, INSIDE); }
    };
    private static final ClassValue<Boolean> SOLID = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> c) { return has(c, Entity.class, Names.CAN_BE_COLLIDED_WITH, Entity.class); }
    };
    private static final ClassValue<Boolean> PICKY = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> c) { return has(c, Entity.class, Names.CAN_COLLIDE_WITH, Entity.class); }
    };

    private static final Class<?>[] SHAPE = {BlockState.class, BlockGetter.class, BlockPos.class, CollisionContext.class};
    private static final ClassValue<Boolean> SHAPED = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> c) { return has(c, BlockBehaviour.class, Names.GET_COLLISION_SHAPE, SHAPE); }
    };
    private static final Class<?>[] SIGNAL = {BlockState.class, BlockGetter.class, BlockPos.class, Direction.class};
    private static final ClassValue<Boolean> POWERS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> c) {
            return has(c, BlockBehaviour.class, Names.GET_SIGNAL, SIGNAL) || has(c, BlockBehaviour.class, Names.GET_DIRECT_SIGNAL, SIGNAL)
                    || has(c, BlockBehaviour.class, "ownSignal", BlockState.class, BlockGetter.class, BlockPos.class);
        }
    };
    private static final Class<?>[] SLOT = {EquipmentSlot.class};
    private static final String WORN_NAME = Arrays.stream(LivingEntity.class.getDeclaredMethods())
            .filter(m -> m.getReturnType() == ItemStack.class && Arrays.equals(m.getParameterTypes(), SLOT)).map(Method::getName).findFirst().orElse(null);
    private static final ClassValue<Boolean> DRESSED = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> c) { return WORN_NAME == null || has(c, LivingEntity.class, WORN_NAME, SLOT); }
    };

    /** Whether what this block collides with may depend on who asks. */
    public static boolean shaped(Block b) { return b.hasDynamicShape() || SHAPED.get(b.getClass()); }

    /** Whether this block may power others. */
    public static boolean powers(Block b) { return POWERS.get(b.getClass()); }

    /** Whether this mob keeps what it wears in its own way. */
    public static boolean dressed(LivingEntity e) { return DRESSED.get(e.getClass()); }

    /** Whether something happens to an entity in this block. */
    public static boolean reacts(Block b) { return REACTS.get(b.getClass()); }

    /** Whether others can stand on or bump into this entity, as with boats and shulkers. */
    public static boolean solid(Object entity) { return SOLID.get(entity.getClass()); }

    /** Whether this entity decides for itself what it bumps into, as boats and minecarts do. */
    public static boolean picky(Entity entity) { return PICKY.get(entity.getClass()); }

    static boolean has(Class<?> c, Class<?> base, String name, Class<?>... params) {
        for (Class<?> k = c; k != null && k != base; k = k.getSuperclass()) {
            try {
                k.getDeclaredMethod(name, params);
                return true;
            } catch (NoSuchMethodException e) {
                // the one above it, then
            } catch (LinkageError e) {
                return true;
            }
        }
        return false;
    }
}
