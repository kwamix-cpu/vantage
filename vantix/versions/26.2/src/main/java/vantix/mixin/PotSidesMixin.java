package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.blockentity.DecoratedPotRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Function;

/** The pictures on a decorated pot are looked up once, not five times for every pot in every frame. Loading packs makes a new renderer. */
@Mixin(DecoratedPotRenderer.class)
public abstract class PotSidesMixin {
    @Unique private static final String SUBMIT = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IILnet/minecraft/world/level/block/entity/PotDecorations;I)V";
    @Unique private final Map<SpriteId, TextureAtlasSprite> vantix$pictures = new IdentityHashMap<>();
    @Unique private final Map<SpriteId, RenderType> vantix$types = new IdentityHashMap<>();

    @WrapOperation(method = SUBMIT, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/model/sprite/SpriteGetter;get(Lnet/minecraft/client/resources/model/sprite/SpriteId;)Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;"))
    private TextureAtlasSprite vantix$picture(SpriteGetter all, SpriteId id, Operation<TextureAtlasSprite> find) {
        TextureAtlasSprite s = vantix$pictures.get(id);
        if (s == null) vantix$pictures.put(id, s = find.call(all, id));
        return s;
    }

    @WrapOperation(method = SUBMIT, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/model/sprite/SpriteId;renderType(Ljava/util/function/Function;)Lnet/minecraft/client/renderer/rendertype/RenderType;"))
    private RenderType vantix$type(SpriteId id, Function<?, RenderType> make, Operation<RenderType> find) {
        RenderType t = vantix$types.get(id);
        if (t == null) vantix$types.put(id, t = find.call(id, make));
        return t;
    }
}
