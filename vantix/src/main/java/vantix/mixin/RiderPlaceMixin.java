package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A rider the server moves goes back to its seat at once, not a tick later beside it. */
@Mixin(ClientPacketListener.class)
public abstract class RiderPlaceMixin {
    @WrapOperation(method = {"handleEntityPositionSync", "handleTeleportEntity"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;hasIndirectPassenger(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean vantix$seated(Entity moved, Entity player, Operation<Boolean> carries) {
        Entity seat = moved.getVehicle();
        if (seat != null) seat.positionRider(moved);
        return carries.call(moved, player);
    }
}
