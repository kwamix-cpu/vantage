package vantix.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.hud.KeptHud;

@Mixin(GameRenderer.class)
public abstract class HudFrameMixin {
    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/state/GuiRenderState;reset()V"))
    private void vantix$frame(DeltaTracker time, boolean world, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        KeptHud.start(world && mc.isGameLoadFinished() && mc.level != null && mc.screen == null && mc.getOverlay() == null, (KeptHud.Drawer) ((GuiRendererAccessor) this).vantix$guiRenderer());
    }

    @WrapWithCondition(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V"))
    private boolean vantix$hud(Gui gui, GuiGraphics g, DeltaTracker time) { return !KeptHud.again(); }

    @WrapWithCondition(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;renderSavingIndicator(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V"))
    private boolean vantix$saving(Gui gui, GuiGraphics g, DeltaTracker time) { return !KeptHud.again(); }

    @WrapWithCondition(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/toasts/ToastManager;render(Lnet/minecraft/client/gui/GuiGraphics;)V"))
    private boolean vantix$toasts(ToastManager toasts, GuiGraphics g) { return !KeptHud.again(); }

    @WrapWithCondition(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;renderDebugOverlay(Lnet/minecraft/client/gui/GuiGraphics;)V"))
    private boolean vantix$debug(Gui gui, GuiGraphics g) { return !KeptHud.again(); }

    @WrapWithCondition(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;renderDeferredSubtitles()V"))
    private boolean vantix$subtitles(Gui gui) { return !KeptHud.again(); }
}
