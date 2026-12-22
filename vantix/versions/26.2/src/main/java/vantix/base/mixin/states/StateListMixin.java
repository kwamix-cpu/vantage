package vantix.base.mixin.states;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSortedMap;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.StateHolder;
import net.minecraft.world.level.block.state.properties.Property;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.memory.States;

import java.util.Map;

/** Puts all states of a block in one table, and leaves out the lists that the game would make for each state. */
@Mixin(StateDefinition.class)
public abstract class StateListMixin<O, S extends StateHolder<O, S>> {
    @Shadow @Final private ImmutableSortedMap<String, Property<?>> propertiesByName;
    @Shadow @Final private ImmutableList<S> states;

    @Redirect(method = "createMultiPropertyStates", at = @At(value = "INVOKE", target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object vantix$skip(Map<Object, Object> byValues, Object values, Object state) { return null; }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void vantix$gather(CallbackInfo ci) {
        States.gather(propertiesByName.values(), states, (state, property, index) -> state.getValue(property));
    }
}
