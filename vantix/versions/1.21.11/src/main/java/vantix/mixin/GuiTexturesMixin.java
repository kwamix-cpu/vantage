package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.TextureSetup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Every letter on screen made a new note of which textures it uses. The last few are kept, since letters share a handful of sheets. */
@Mixin(TextureSetup.class)
public abstract class GuiTexturesMixin {
    @Unique private static final TextureSetup[] vantix$kept = new TextureSetup[8];
    @Unique private static GpuTextureView vantix$light;
    @Unique private static int vantix$last, vantix$next;

    @WrapMethod(method = "singleTextureWithLightmap")
    private static TextureSetup vantix$again(GpuTextureView texture, GpuSampler sampler, Operation<TextureSetup> make) {
        Minecraft mc = Minecraft.getInstance();
        GpuTextureView light = mc.gameRenderer.lightTexture().getTextureView();
        TextureSetup[] kept = vantix$kept;
        if (light != vantix$light) {
            java.util.Arrays.fill(kept, null);
            vantix$light = light;
        }
        for (int n = 0; n < kept.length; n++) {
            int i = vantix$last + n & kept.length - 1;
            TextureSetup s = kept[i];
            if (s != null && s.texure0() == texture && s.sampler0() == sampler) {
                vantix$last = i;
                return s;
            }
        }
        TextureSetup s = make.call(texture, sampler);
        vantix$last = vantix$next;
        kept[vantix$next] = s;
        vantix$next = vantix$next + 1 & kept.length - 1;
        return s;
    }
}
