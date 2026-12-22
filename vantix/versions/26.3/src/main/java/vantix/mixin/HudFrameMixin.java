package vantix.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.hud.KeptHud;

@Mixin(Gui.class)
public abstract class HudFrameMixin {
    @Shadow private @Nullable Screen screen;
    @Shadow private @Nullable Overlay overlay;

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void vantix$frame(DeltaTracker time, boolean world, boolean loaded, CallbackInfo ci) {
        var drawer = (KeptHud.Drawer) ((GuiRendererAccessor) Minecraft.getInstance().gameRenderer).vantix$guiRenderer();
        if (KeptHud.start(world && loaded && screen == null && overlay == null, drawer)) ci.cancel();
    }
}
