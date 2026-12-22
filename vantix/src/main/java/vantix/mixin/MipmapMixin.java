package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;

/** The smaller sizes of all textures are made on every free core at once, not one after the other. */
@Mixin(SpriteLoader.class)
public abstract class MipmapMixin {
    @WrapOperation(method = "stitch", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;runAsync(Ljava/lang/Runnable;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<Void> vantix$sizes(Runnable all, Executor executor, Operation<CompletableFuture<Void>> game, @Local Map<Identifier, TextureAtlasSprite> sprites, @Local(ordinal = 6) int sizes) {
        List<TextureAtlasSprite> list = List.copyOf(sprites.values());
        AtomicInteger next = new AtomicInteger();
        Runnable some = () -> {
            for (int i; (i = next.getAndIncrement()) < list.size(); ) list.get(i).contents().increaseMipLevel(sizes);
        };
        CompletableFuture<?>[] parts = new CompletableFuture[Math.clamp(list.size() / 32, 1, Runtime.getRuntime().availableProcessors())];
        for (int i = 0; i < parts.length; i++) parts[i] = game.call(some, executor);
        return CompletableFuture.allOf(parts);
    }
}
