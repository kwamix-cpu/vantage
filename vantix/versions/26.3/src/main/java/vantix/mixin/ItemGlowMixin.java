package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import vantix.compat.ItemGlow;
import vantix.config.Prefs;

/** Items with textures that glow. */
@Mixin(CuboidItemModelWrapper.class)
public abstract class ItemGlowMixin {
    /** With the glowing parts, worked out once the textures are there. */
    @Unique private ItemQuads vantix$lit;

    @ModifyExpressionValue(method = "update", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/item/CuboidItemModelWrapper;itemQuads:Lnet/minecraft/client/resources/model/geometry/ItemQuads;"))
    private ItemQuads vantix$glow(ItemQuads was) {
        if (!Prefs.World.GLOWING.on()) return was;
        if (vantix$lit == null) vantix$lit = vantix$with(was);
        return vantix$lit;
    }

    @Unique private static ItemQuads vantix$with(ItemQuads was) {
        var all = ItemGlow.with(was.all());
        return all == was.all() ? was : ItemQuads.split(all);
    }
}
