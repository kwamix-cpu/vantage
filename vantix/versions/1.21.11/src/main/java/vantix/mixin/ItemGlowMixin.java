package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.item.BlockModelWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import vantix.compat.ItemGlow;
import vantix.config.Prefs;

import java.util.List;

/** Items with textures that glow. */
@Mixin(BlockModelWrapper.class)
public abstract class ItemGlowMixin {
    /** With the glowing parts, worked out once the textures are there. */
    @Unique private List<BakedQuad> vantix$lit;

    @ModifyExpressionValue(method = "update", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/item/BlockModelWrapper;quads:Ljava/util/List;"))
    private List<BakedQuad> vantix$glow(List<BakedQuad> was) {
        if (!Prefs.World.GLOWING.on()) return was;
        if (vantix$lit == null) vantix$lit = ItemGlow.with(was);
        return vantix$lit;
    }
}
