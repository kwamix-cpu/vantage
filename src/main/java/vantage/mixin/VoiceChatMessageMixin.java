package vantage.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 2.0.4: Simple Voice Chat writes "Microphone unavailable" to the chat from its microphone thread. Measuring that line can put
 * new letters in the font texture, which only the game's own thread may do: the game closed for players without a microphone.
 * The line is written by the game's thread instead.
 */
@Pseudo
@Mixin(targets = "de.maxhenkel.voicechat.voice.client.ChatUtils", remap = false)
public abstract class VoiceChatMessageMixin {
    @Shadow public static void sendPlayerMessage(Component message) {}

    @Inject(method = "sendPlayerMessage", at = @At("HEAD"), cancellable = true, require = 0)
    private static void vantage$onGameThread(Component message, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isSameThread()) return;
        ci.cancel();
        mc.execute(() -> sendPlayerMessage(message));
    }
}
