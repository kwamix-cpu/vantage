package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.pack.OldShaders;

import java.util.Map;

/** See {@link OldShaders}. */
@Mixin(ShaderManager.class)
public abstract class OldShaderMixin {
    @ModifyExpressionValue(method = "loadConfigs", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/resources/ResourceManager;listResources(Ljava/lang/String;Lnet/minecraft/server/packs/resources/ResourceManager$Selector;)Ljava/util/Map;"))
    private static Map<Identifier, Resource> vantix$old(Map<Identifier, Resource> all, @Local(argsOnly = true) ResourceManager from) { return OldShaders.replace(all, from); }
}
