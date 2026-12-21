package vantage.mixin;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;

/**
 * On 26.2 this draws the watched player's own hand in first-person replays. 26.3 rebuilt first-person
 * hand drawing around render states, so replays show no hand on 26.3 for now.
 */
@Mixin(GameRenderer.class)
public abstract class PovHandMixin {
}
