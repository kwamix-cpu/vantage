package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.texture.AbstractTexture;
import com.mojang.blaze3d.systems.SamplerCache;
import net.minecraft.client.renderer.texture.TextureManager;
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

    @Unique private List<PreparedRenderType.Texture> vantix$list;
    @Unique private AbstractTexture[] vantix$from;
    @Unique private RenderSetup.TextureBinding[] vantix$binds;
    @Unique private int vantix$when;

    @WrapMethod(method = "prepareTextures")
    private List<PreparedRenderType.Texture> vantix$kept(TextureManager all, SamplerCache samplers, GpuTextureView overlay, GpuTextureView light, Operation<List<PreparedRenderType.Texture>> make) {
        if (vantix$list != null && vantix$when == TextureTimes.changes && vantix$right(samplers, overlay, light)) return vantix$list;
        List<PreparedRenderType.Texture> list = make.call(all, samplers, overlay, light);
        // asking for a texture can add it, so this comes after the list was made
        int when = TextureTimes.changes;
        if (vantix$binds == null) vantix$binds = textures.values().toArray(new RenderSetup.TextureBinding[0]);
        vantix$from = new AbstractTexture[vantix$binds.length];
        for (int i = 0; i < vantix$from.length; i++) vantix$from[i] = all.getTexture(vantix$binds[i].location());
        vantix$when = when;
        return vantix$list = list;
    }

    @Unique private boolean vantix$right(SamplerCache samplers, GpuTextureView overlay, GpuTextureView light) {
        List<PreparedRenderType.Texture> list = vantix$list;
        int at = 0;
        if (list.size() != vantix$from.length + (useOverlay ? 1 : 0) + (useLightmap ? 1 : 0)) return false;
        if (useOverlay && !vantix$is(list.get(at++), overlay, samplers.getClampToEdge(FilterMode.LINEAR))) return false;
        if (useLightmap && !vantix$is(list.get(at++), light, samplers.getClampToEdge(FilterMode.LINEAR))) return false;
        for (int i = 0; i < vantix$from.length; i++) {
            GpuSampler own = vantix$binds[i].sampler().get();
            if (!vantix$is(list.get(at++), vantix$from[i].getTextureView(), own != null ? own : vantix$from[i].getSampler())) return false;
        }
        return true;
    }

    @Unique private static boolean vantix$is(PreparedRenderType.Texture t, GpuTextureView view, GpuSampler sampler) { return t.textureView() == view && t.sampler() == sampler; }
}
