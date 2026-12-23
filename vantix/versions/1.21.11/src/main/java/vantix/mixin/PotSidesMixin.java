package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.blockentity.DecoratedPotRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.MaterialSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.IdentityHashMap;
import java.util.Map;

/** The pictures on a decorated pot are looked up once, not five times for every pot in every frame. Loading packs makes a new renderer. */
@Mixin(DecoratedPotRenderer.class)
public abstract class PotSidesMixin {
    @Unique private final Map<Material, TextureAtlasSprite> vantix$pictures = new IdentityHashMap<>();

    @WrapOperation(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IILnet/minecraft/world/level/block/entity/PotDecorations;I)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/model/MaterialSet;get(Lnet/minecraft/client/resources/model/Material;)Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;"))
    private TextureAtlasSprite vantix$picture(MaterialSet all, Material id, Operation<TextureAtlasSprite> find) {
        TextureAtlasSprite s = vantix$pictures.get(id);
        if (s == null) vantix$pictures.put(id, s = find.call(all, id));
        return s;
    }
}
