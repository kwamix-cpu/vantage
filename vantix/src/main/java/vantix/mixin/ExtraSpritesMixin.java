package vantix.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceList;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import vantix.ctm.ExtraSprites;
import vantix.ctm.Rules;

import java.util.ArrayList;
import java.util.List;

@Mixin(SpriteSourceList.class)
public abstract class ExtraSpritesMixin {
    @ModifyArg(method = "load", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/atlas/SpriteSourceList;<init>(Ljava/util/List;)V"))
    private static List<SpriteSource> vantix$more(List<SpriteSource> sources, @Local(argsOnly = true) ResourceManager files, @Local(argsOnly = true) Identifier atlas) {
        boolean blocks = atlas.getPath().equals("blocks");
        if (!atlas.getNamespace().equals("minecraft") || !blocks && !atlas.getPath().equals("items") || Rules.of(files).nothing()) return sources;
        List<SpriteSource> more = new ArrayList<>(sources);
        more.add(new ExtraSprites(blocks));
        return more;
    }
}
