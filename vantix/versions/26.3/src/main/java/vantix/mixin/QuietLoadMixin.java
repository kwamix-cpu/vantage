package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.compat.Mc;
import vantix.hud.QuietLoad;

/** Draws what you were looking at and a thin bar, in place of the full loading screen. */
@Mixin(LoadingOverlay.class)
public abstract class QuietLoadMixin {
    @Shadow @Final private ReloadInstance reload;
    @Shadow private float currentProgress;

    @WrapMethod(method = "extractRenderState")
    private void vantix$quietly(GuiGraphicsExtractor g, int mouseX, int mouseY, float part, Operation<Void> full) {
        if (!((QuietLoad) this).vantix$quiet()) {
            full.call(g, mouseX, mouseY, part);
            return;
        }
        Screen s = Mc.screen();
        if (s != null) s.extractRenderStateWithTooltipAndSubtitles(g, mouseX, mouseY, part);
        else Minecraft.getInstance().gui.hud.extractDeferredSubtitles();
        currentProgress = Mth.clamp(currentProgress * 0.95F + reload.getActualProgress() * 0.05F, 0, 1);
        g.nextStratum();
        g.fill(0, 0, g.guiWidth(), 2, 0x60000000);
        g.fill(0, 0, Math.round(g.guiWidth() * currentProgress), 2, 0xFFFFFFFF);
    }
}
