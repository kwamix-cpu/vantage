package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.terrain.Chunks;
import vantix.terrain.Switch;

@Mixin(LevelRenderer.class)
public abstract class ChunkPrepareMixin {
    @Shadow @Final private ObjectArrayList<SectionRenderDispatcher.RenderSection> visibleSections;
    @Shadow @Final private Minecraft minecraft;

    @Unique private final Chunks vantix$chunks = new Chunks();

    @ModifyReturnValue(method = "prepareCullFrustum", at = @At("RETURN"))
    private Frustum vantix$view(Frustum frustum) { return Chunks.sight = frustum; }

    @Inject(method = "prepareChunkRenders", at = @At("HEAD"), cancellable = true)
    private void vantix$prepare(Matrix4fc view, double x, double y, double z, CallbackInfoReturnable<ChunkSectionsToRender> cir) {
        if (Switch.on) cir.setReturnValue(vantix$chunks.prepare(visibleSections, minecraft.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView(), view, new Vec3(x, y, z)));
    }
}
