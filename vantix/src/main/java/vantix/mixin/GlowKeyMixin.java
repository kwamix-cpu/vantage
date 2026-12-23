package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Whether you are a spectator only matters for outlines while their key is held. The game looks it up for everything it draws. */
@Mixin(Minecraft.class)
public abstract class GlowKeyMixin {
    @Shadow @Final public Options options;

    @WrapOperation(method = "shouldEntityAppearGlowing", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isSpectator()Z"))
    private boolean vantix$keyFirst(LocalPlayer player, Operation<Boolean> look) { return options.keySpectatorOutlines.isDown() && look.call(player); }
}
