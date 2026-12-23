package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.attribute.LerpFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Sky colour, fog and the like are asked for many times a frame. One that didn't change between ticks needs no work, and any other is worked out once a frame. */
@Mixin(targets = "net.minecraft.world.attribute.EnvironmentAttributeProbe$ValueProbe")
public abstract class WorldValueMixin {
    @Unique private Object vantix$from, vantix$to, vantix$value;
    @Unique private float vantix$part;

    @WrapOperation(method = "get", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/attribute/LerpFunction;apply(FLjava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object vantix$once(LerpFunction<Object> between, float part, Object from, Object to, Operation<Object> work) {
        if (from == to) return to;
        if (vantix$value == null || vantix$part != part || vantix$from != from || vantix$to != to) {
            vantix$value = work.call(between, part, from, to);
            vantix$part = part;
            vantix$from = from;
            vantix$to = to;
        }
        return vantix$value;
    }
}
