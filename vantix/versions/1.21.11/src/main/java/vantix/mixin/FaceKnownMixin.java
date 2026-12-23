package vantix.mixin;

import net.minecraft.client.renderer.block.ModelBlockRenderer;
import org.spongepowered.asm.mixin.Mixin;

/** {@link vantix.Fitting} changes how this asks what it already knows about a side. */
@Mixin(ModelBlockRenderer.class)
public abstract class FaceKnownMixin {}
