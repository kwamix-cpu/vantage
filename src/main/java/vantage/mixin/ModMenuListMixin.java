package vantage.mixin;

import net.fabricmc.loader.api.ModContainer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantage.compat.Bundled;

/** Mod Menu shows Vantage as one mod: what's inside its jar isn't listed or checked for updates. */
@Pseudo
@Mixin(targets = "com.terraformersmc.modmenu.util.mod.fabric.FabricMod", remap = false)
public abstract class ModMenuListMixin {
    @Shadow @Final protected ModContainer container;

    @Inject(method = "isHidden", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$inside(CallbackInfoReturnable<Boolean> cir) {
        if (Bundled.unlisted(container)) cir.setReturnValue(true);
    }

    @Inject(method = "allowsUpdateChecks", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$comesWithVantage(CallbackInfoReturnable<Boolean> cir) {
        if (Bundled.inside(container)) cir.setReturnValue(false);
    }
}
