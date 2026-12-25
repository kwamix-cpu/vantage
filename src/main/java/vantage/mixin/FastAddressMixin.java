package vantage.mixin;

import net.minecraft.client.multiplayer.resolver.AddressCheck;
import net.minecraft.client.multiplayer.resolver.ResolvedServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerNameResolver;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantage.net.FastAddress;

import java.util.Optional;

/** Joining a server with several addresses uses the one that answers fastest. */
@Mixin(ServerNameResolver.class)
public abstract class FastAddressMixin {
    @Shadow @Final private AddressCheck addressCheck;

    @Inject(method = "resolveAddress", at = @At("RETURN"), cancellable = true, require = 0)
    private void vantage$fastest(ServerAddress name, CallbackInfoReturnable<Optional<ResolvedServerAddress>> cir) {
        try {
            if (cir.getReturnValue().isEmpty()) return;
            var better = FastAddress.better(cir.getReturnValue().get().asInetSocketAddress(),
                    a -> addressCheck.isAllowed(ResolvedServerAddress.from(a)));
            if (better != null) cir.setReturnValue(Optional.of(ResolvedServerAddress.from(better)));
        } catch (Throwable t) {
            vantage.Vantage.LOG.debug("fastest address failed", t);
        }
    }
}
