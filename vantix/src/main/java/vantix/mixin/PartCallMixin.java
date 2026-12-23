package vantix.mixin;

import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;

/** {@link vantix.Fitting} puts {@link vantix.perf.Call} into what other mods add here. */
@Mixin(ModelPart.class)
public abstract class PartCallMixin {}
