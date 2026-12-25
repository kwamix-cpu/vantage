package vantage.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.client.renderer.debug.EntityHitboxDebugRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.tweaks.Hitboxes;

import java.util.List;

/** Hitboxes without F3 + B: the game's own hitbox drawing joins the list even while the debug option is off. */
@Mixin(DebugRenderer.class)
public abstract class HitboxAlwaysMixin {
    @Shadow @Final private List<DebugRenderer.SimpleDebugRenderer> renderers;
    @Unique private boolean vantage$always;

    @Shadow public abstract void refreshRendererList();

    @Inject(method = "refreshRendererList", at = @At("RETURN"), require = 0)
    private void vantage$add(CallbackInfo ci) {
        vantage$always = Hitboxes.always();
        if (vantage$always && renderers.stream().noneMatch(r -> r instanceof EntityHitboxDebugRenderer))
            renderers.add(new EntityHitboxDebugRenderer(Minecraft.getInstance()));
    }

    @Inject(method = "emitGizmos", at = @At("HEAD"), require = 0)
    private void vantage$changed(CallbackInfo ci) { if (vantage$always != Hitboxes.always()) refreshRendererList(); }
}
