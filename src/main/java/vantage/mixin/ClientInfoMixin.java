package vantage.mixin;

import net.minecraft.client.Options;
import net.minecraft.server.level.ClientInformation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantage.net.Quiet;

/** Low ping mode: the render distance the server hears is lower during a fight. Your own setting doesn't change. */
@Mixin(Options.class)
public abstract class ClientInfoMixin {
    @Inject(method = "buildPlayerInformation", at = @At("RETURN"), cancellable = true, require = 0)
    private void vantage$chunks(CallbackInfoReturnable<ClientInformation> cir) {
        ClientInformation i = cir.getReturnValue();
        int d = Quiet.chunks(i.viewDistance());
        if (d == i.viewDistance()) return;
        cir.setReturnValue(new ClientInformation(i.language(), d, i.chatVisibility(), i.chatColors(), i.modelCustomisation(),
                i.mainHand(), i.textFilteringEnabled(), i.allowsListing(), i.particleStatus()));
    }
}
