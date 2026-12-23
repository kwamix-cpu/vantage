package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** When the game draws a map itself, the map's 16384 pixels take their colours from a table. */
@Mixin(targets = "net.minecraft.client.resources.MapTextureManager$MapInstance")
public abstract class MapColorMixin {
    @Unique private static int[] vantix$colors;

    @WrapOperation(method = "updateTextureIfNeeded", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/MapColor;getColorFromPackedId(I)I"))
    private int vantix$color(int id, Operation<Integer> work) {
        int[] colors = vantix$colors;
        if (colors == null) {
            colors = new int[256];
            for (int i = 0; i < 256; i++) colors[i] = work.call(i);
            vantix$colors = colors;
        }
        return colors[id & 255];
    }
}
