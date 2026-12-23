package vantix.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.debugchart.AbstractDebugChart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.ChartBars;

/** See {@link ChartBars}. */
@Mixin(AbstractDebugChart.class)
public abstract class ChartMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void vantix$begin(GuiGraphicsExtractor to, int x, int width, int bottom, CallbackInfo ci) { ChartBars.begin(); }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void vantix$end(GuiGraphicsExtractor to, int x, int width, int bottom, CallbackInfo ci) { ChartBars.end(to.guiRenderState); }
}
