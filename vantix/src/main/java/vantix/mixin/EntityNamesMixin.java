package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** A named entity makes a copy of its name each time it is asked. Here it makes one for each new name. Without riders, no riders are counted. */
@Mixin(Entity.class)
public abstract class EntityNamesMixin {
    @Unique private Component[] vantix$name;

    @Shadow public abstract boolean isVehicle();

    @WrapOperation(method = "getName", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;removeAction(Lnet/minecraft/network/chat/Component;)Lnet/minecraft/network/chat/Component;"))
    private Component vantix$once(Component given, Operation<Component> copy) {
        Component[] name = vantix$name; // both in one, as more than one thread can ask
        if (name == null || name[0] != given) vantix$name = name = new Component[]{given, copy.call(given)};
        return name[1];
    }

    @WrapMethod(method = "countPlayerPassengers")
    private int vantix$riders(Operation<Integer> count) { return isVehicle() ? count.call() : 0; }
}
