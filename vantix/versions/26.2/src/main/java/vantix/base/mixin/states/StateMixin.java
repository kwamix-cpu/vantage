package vantix.base.mixin.states;

import net.minecraft.world.level.block.state.StateHolder;
import net.minecraft.world.level.block.state.properties.Property;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import vantix.memory.States;

/** A state finds its values and the states next to it in its block's table: see {@link States}. */
@Mixin(StateHolder.class)
@SuppressWarnings("unchecked")
public abstract class StateMixin<O, S> implements States.Member {
    @Shadow @Final protected O owner;
    @Mutable @Shadow @Final private Property<?>[] propertyKeys;
    @Mutable @Shadow @Final private Comparable<?>[] propertyValues;
    @Shadow private S[][] neighbors;
    @Unique private @Nullable States vantix$states;
    @Unique private int vantix$number;

    @Override
    public void vantix$join(States states, int number) {
        vantix$states = states;
        vantix$number = number;
        propertyKeys = states.properties;
        propertyValues = null;
        neighbors = null;
    }

    @Redirect(method = {"getNullableValue", "lambda$getValues$0"}, at = @At(value = "FIELD", target = "Lnet/minecraft/world/level/block/state/StateHolder;propertyValues:[Ljava/lang/Comparable;", args = "array=get"))
    private Comparable<?> vantix$value(Comparable<?>[] own, int index) {
        States states = vantix$states;
        return states == null ? own[index] : states.value(vantix$number, index);
    }

    /**
     * @author KwamiX
     * @reason this is asked for all the time, and an injection here would make an object each time
     */
    @Overwrite
    private <T extends Comparable<T>, V extends T> S setValueInternal(Property<T> property, int index, V value) {
        int place = property.getInternalIndex(value);
        if (place < 0) throw new IllegalArgumentException("Cannot set property " + property + " to " + value + " on " + owner + ", it is not an allowed value");
        States states = vantix$states;
        return states == null ? neighbors[index][place] : (S) states.with(vantix$number, index, place);
    }
}
