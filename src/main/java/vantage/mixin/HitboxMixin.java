package vantage.mixin;

import net.minecraft.client.renderer.debug.EntityHitboxDebugRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.tweaks.Hitboxes;

/** Draws Vantage's hitbox instead of the game's while they're on. */
@Mixin(EntityHitboxDebugRenderer.class)
public abstract class HitboxMixin {
    @Inject(method = "showHitboxes", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$draw(Entity entity, float partialTick, boolean server, CallbackInfo ci) {
        if (!server && Hitboxes.draw(entity, partialTick)) ci.cancel();
    }
}
