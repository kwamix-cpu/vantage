package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.texture.AbstractTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import vantix.draw.TextureTimes;

/** For every kind of drawing in every frame, the game puts together the list of textures it uses. It's kept here until one of them changes. */
@Mixin(RenderSetup.class)
public abstract class SetupTexturesMixin {
    @Shadow @Final Map<String, RenderSetup.TextureBinding> textures;
    @Shadow @Final boolean useLightmap;
    @Shadow @Final boolean useOverlay;

    @Unique private Map<String, RenderSetup.TextureAndSampler> vantix$list;
    @Unique private AbstractTexture[] vantix$from;
    @Unique private String[] vantix$names;
    @Unique private RenderSetup.TextureBinding[] vantix$binds;
    @Unique private int vantix$when;

    @WrapMethod(method = "getTextures")
    private Map<String, RenderSetup.TextureAndSampler> vantix$kept(Operation<Map<String, RenderSetup.TextureAndSampler>> make) {
        if (vantix$list != null && vantix$when == TextureTimes.changes && vantix$right()) return vantix$list;
        Map<String, RenderSetup.TextureAndSampler> list = make.call();
        // asking for a texture can add it, so this comes after the list was made
        int when = TextureTimes.changes;
        if (vantix$binds == null) {
            vantix$binds = textures.values().toArray(new RenderSetup.TextureBinding[0]);
            vantix$names = textures.keySet().toArray(new String[0]);
        }
        var all = Minecraft.getInstance().getTextureManager();
        vantix$from = new AbstractTexture[vantix$binds.length];
        for (int i = 0; i < vantix$from.length; i++) vantix$from[i] = all.getTexture(vantix$binds[i].location());
        vantix$when = when;
        return vantix$list = list;
    }

    @Unique private boolean vantix$right() {
        var game = Minecraft.getInstance().gameRenderer;
        GpuSampler smooth = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        if (useOverlay && !vantix$is("Sampler1", game.overlayTexture().getTextureView(), smooth)) return false;
        if (useLightmap && !vantix$is("Sampler2", game.lightTexture().getTextureView(), smooth)) return false;
        for (int i = 0; i < vantix$from.length; i++) {
            GpuSampler own = vantix$binds[i].sampler().get();
            if (!vantix$is(vantix$names[i], vantix$from[i].getTextureView(), own != null ? own : vantix$from[i].getSampler())) return false;
        }
        return true;
    }

    @Unique private boolean vantix$is(String name, GpuTextureView view, GpuSampler sampler) {
        RenderSetup.TextureAndSampler t = vantix$list.get(name);
        return t != null && t.textureView() == view && t.sampler() == sampler;
    }
}
