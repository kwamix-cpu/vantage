package vantix.speed.mixin.many;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerPlayerConnection;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Set;

/** Who sees an entity. Most are too far away for a player whatever their size, which is quick to tell. */
@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity")
abstract class TrackedMixin {
    @Shadow @Final Entity entity;
    @Shadow @Final private int range;
    @Shadow @Final private Set<ServerPlayerConnection> seenBy;

    @Shadow public abstract void removePlayer(ServerPlayer player);

    @Shadow protected abstract int scaledRange(int range);

    @WrapMethod(method = "updatePlayer")
    private void vantix$update(ServerPlayer player, Operation<Void> game) {
        double x = player.getX() - entity.getX(), z = player.getZ() - entity.getZ(), most = Math.max(2, player.requestedViewDistance()) * 16.0;
        // a view distance past what the world gives only makes this say no less often
        if (player != entity && x * x + z * z > most * most) {
            if (!seenBy.isEmpty()) removePlayer(player);
            return;
        }
        game.call(player);
    }

    @WrapMethod(method = "getEffectiveRange")
    private int vantix$range(Operation<Integer> game) { return entity.getPassengers().isEmpty() ? scaledRange(range) : game.call(); }
}
