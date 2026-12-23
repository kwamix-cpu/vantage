package vantix.mixin.with.scalablelux;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** With ScalableLux a new piece of land was made up to four times: for each part of its light, and once it's all there. The last one is enough. */
@Mixin(value = ClientPacketListener.class, priority = 1200)
public abstract class ChunkOnceMixin {
    @Unique private boolean vantix$arrives;

    @WrapMethod(method = "handleLevelChunkWithLight")
    private void vantix$arrives(ClientboundLevelChunkWithLightPacket packet, Operation<Void> game) {
        boolean before = vantix$arrives;
        vantix$arrives = true;
        try {
            game.call(packet);
        } finally {
            vantix$arrives = before;
        }
    }

    @ModifyVariable(method = "applyLightData", at = @At("HEAD"), argsOnly = true)
    private boolean vantix$once(boolean redraw) { return redraw && !vantix$arrives; }
}
