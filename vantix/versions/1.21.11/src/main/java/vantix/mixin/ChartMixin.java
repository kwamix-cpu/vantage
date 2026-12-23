package vantix.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.debugchart.AbstractDebugChart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.ChartBars;

/** See {@link ChartBars}. */
@Mixin(AbstractDebugChart.class)
public abstract class ChartMixin {
    @Inject(method = "drawChart", at = @At("HEAD"))
    private void vantix$begin(GuiGraphics to, int x, int width, CallbackInfo ci) { ChartBars.begin(); }

    @Inject(method = "drawChart", at = @At("RETURN"))
    private void vantix$end(GuiGraphics to, int x, int width, CallbackInfo ci) { ChartBars.end(to.guiRenderState); }
}
