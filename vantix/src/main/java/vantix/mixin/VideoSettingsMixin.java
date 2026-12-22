package vantix.mixin;

import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.compat.Mc;
import vantix.ui.MenuScreen;
import vantix.ui.pages.Pages;

/** Video Settings opens Vantix's screen. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.gui.VideoSettingsScreen", remap = false)
public abstract class VideoSettingsMixin {
    @Inject(method = "createScreen*", at = @At("HEAD"), cancellable = true, require = 0)
    private static void vantix$open(CallbackInfoReturnable<Screen> cir) {
        // settings that couldn't be read get their own screen first, which asks what to do about it
        if (!SodiumClientMod.options().isReadOnly()) cir.setReturnValue(new MenuScreen(Mc.screen(), Pages.SCREEN));
    }
}
