package vantix.mixin;

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import vantix.model.Opaque;

import java.util.Map;

/** Every mob looks up how it's drawn a few times a frame: a map that only compares references does that faster. */
@Mixin(EntityRenderDispatcher.class)
public abstract class RendererMapMixin {
    @Shadow private Map<EntityType<?>, EntityRenderer<?, ?>> renderers;

    @Inject(method = "onResourceManagerReload", at = @At("RETURN"))
    private void vantix$map(CallbackInfo ci) {
        renderers = new Reference2ObjectOpenHashMap<>(renderers, 0.5F);
        Opaque.forget();
    }
}
