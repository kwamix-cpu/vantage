package vantage.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import vantage.config.Extras.Overlays;

/** The colour over an item that's cooling down. */
@Mixin(GuiGraphicsExtractor.class)
public abstract class CooldownMixin {
    @ModifyConstant(method = "itemCooldown", constant = @Constant(intValue = Integer.MAX_VALUE), require = 0)
    private int vantage$cooldown(int color) { return Overlays.COOLDOWN.isDefault() ? color : Overlays.COOLDOWN.argb(); }
}
