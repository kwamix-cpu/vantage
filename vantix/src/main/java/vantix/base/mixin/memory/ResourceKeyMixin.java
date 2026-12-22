package vantix.base.mixin.memory;

import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.memory.Keys;

/** Keeps the names of everything in the registries in a smaller table, see {@link Keys}. */
@Mixin(ResourceKey.class)
abstract class ResourceKeyMixin {
    @Invoker("<init>")
    private static <T> ResourceKey<T> vantix$make(Identifier registry, Identifier name) {
        throw new AssertionError();
    }

    @Inject(method = "create(Lnet/minecraft/resources/Identifier;Lnet/minecraft/resources/Identifier;)Lnet/minecraft/resources/ResourceKey;", at = @At("HEAD"), cancellable = true)
    private static void vantix$find(Identifier registry, Identifier name, CallbackInfoReturnable<ResourceKey<?>> cir) {
        cir.setReturnValue(Keys.of(registry, name, ResourceKeyMixin::vantix$make));
    }
}
