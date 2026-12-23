package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantix.text.Widths;

@Mixin(Font.class)
public abstract class WidthsMixin {
    @Unique private Widths vantix$widths;

    @WrapMethod(method = "width(Ljava/lang/String;)I")
    private int vantix$known(String line, Operation<Integer> measure) {
        if (line == null || !RenderSystem.isOnRenderThread()) return measure.call(line);
        if (vantix$widths == null) vantix$widths = new Widths();
        return vantix$widths.width(line, measure::call);
    }
}
