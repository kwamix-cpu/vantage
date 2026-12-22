package vantage.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The number of mods on Mod Menu's button is the number in its list. */
@Pseudo
@Mixin(targets = "com.terraformersmc.modmenu.ModMenu", remap = false)
public abstract class ModMenuCountMixin {
    /** The third setting it reads is whether hidden mods count. */
    @ModifyVariable(method = "getDisplayedModCount", at = @At("STORE"), ordinal = 2, require = 0)
    private static boolean vantage$onlyListed(boolean countHidden) { return false; }
}
