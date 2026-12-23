package vantix.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import vantix.compat.Mc;
import vantix.ui.MenuScreen;
import vantix.ui.pages.Pages;

/** Video Settings opens Vantix's screen. {@link VideoSettingsMixin} does it when Sodium has put its own there. */
@Mixin(Minecraft.class)
public abstract class VideoScreenMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen vantix$open(Screen screen) { return screen instanceof VideoSettingsScreen ? new MenuScreen(Mc.screen(), Pages.SCREEN) : screen; }
}
