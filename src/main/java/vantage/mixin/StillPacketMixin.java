package vantage.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundBlockEventPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.vantix.Still;

/** Lids that open, bells that ring, and signs and heads with new data. At the end, which only the game's own thread reaches. */
@Mixin(ClientPacketListener.class)
public abstract class StillPacketMixin {
    @Inject(method = "handleBlockEvent", at = @At("RETURN"), require = 0)
    private void vantage$event(ClientboundBlockEventPacket packet, CallbackInfo ci) { Still.changedAt(packet.getPos()); }

    @Inject(method = "handleBlockEntityData", at = @At("RETURN"), require = 0)
    private void vantage$data(ClientboundBlockEntityDataPacket packet, CallbackInfo ci) { Still.changedAt(packet.getPos()); }
}
