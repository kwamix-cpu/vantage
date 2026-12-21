package vantage.mixin;

import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import org.spongepowered.asm.mixin.Mixin;

/** 26.3 draws the first-person hand from a render state; the replay's through-their-eyes hand isn't ported yet. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public interface PovHandAccessor {
}
