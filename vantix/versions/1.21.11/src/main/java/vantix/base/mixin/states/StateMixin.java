package vantix.base.mixin.states;

import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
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
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.memory.States;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** A state finds its values and the states next to it in its block's table: see {@link States}. */
@Mixin(StateHolder.class)
@SuppressWarnings("unchecked")
public abstract class StateMixin<O, S> implements States.Member {
    @Shadow @Final protected O owner;
    @Mutable @Shadow @Final private Reference2ObjectArrayMap<Property<?>, Comparable<?>> values;
    @Unique private @Nullable States vantix$states;
    @Unique private int vantix$number;

    @Override
    public void vantix$join(States states, int number) {
        vantix$states = states;
        vantix$number = number;
        values = null;
    }

    @Redirect(method = {"getValue", "getNullableValue", "setValue", "trySetValue"}, at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/objects/Reference2ObjectArrayMap;get(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object vantix$value(@Nullable Reference2ObjectArrayMap<?, ?> own, Object property) {
        States states = vantix$states;
        if (states == null) return own.get(property);
        int index = states.index(property);
        return index < 0 ? null : states.value(vantix$number, index);
    }

    @Redirect(method = "hasProperty", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/objects/Reference2ObjectArrayMap;containsKey(Ljava/lang/Object;)Z"))
    private boolean vantix$has(@Nullable Reference2ObjectArrayMap<?, ?> own, Object property) {
        States states = vantix$states;
        return states == null ? own.containsKey(property) : states.index(property) >= 0;
    }

    @Inject(method = "getProperties", at = @At("HEAD"), cancellable = true)
    private void vantix$properties(CallbackInfoReturnable<Collection<Property<?>>> ci) {
        if (vantix$states != null) ci.setReturnValue(List.of(vantix$states.properties));
    }

    @Inject(method = "getValues", at = @At("HEAD"), cancellable = true)
    private void vantix$values(CallbackInfoReturnable<Map<Property<?>, Comparable<?>>> ci) {
        States states = vantix$states;
        if (states != null) ci.setReturnValue(new Reference2ObjectArrayMap<>(states.properties.clone(), states.values(vantix$number)));
    }

    /** The table takes the place of these lists. */
    @Inject(method = "populateNeighbours", at = @At("HEAD"), cancellable = true)
    private void vantix$skip(CallbackInfo ci) { ci.cancel(); }

    /**
     * @author KwamiX
     * @reason this is asked for all the time, and an injection here would make an object each time
     */
    @Overwrite
    private <T extends Comparable<T>, V extends T> S setValueInternal(Property<T> property, V value, Comparable<?> now) {
        if (now.equals(value)) return (S) this;
        int place = property.getInternalIndex(value);
        if (place < 0) throw new IllegalArgumentException("Cannot set property " + property + " to " + value + " on " + owner + ", it is not an allowed value");
        return (S) vantix$states.with(vantix$number, vantix$states.index(property), place);
    }
}
