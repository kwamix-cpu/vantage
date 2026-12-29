package vantage.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.badge.CapeWave;

/** Verified players' Vantage capes wave (see {@link CapeWave}). The WaveyCapes mod takes the game's cape away, so with it this never runs and nothing is drawn twice. */
@Mixin(CapeLayer.class)
public abstract class CapeWaveMixin extends RenderLayer<AvatarRenderState, PlayerModel> {
    private CapeWaveMixin(RenderLayerParent<AvatarRenderState, PlayerModel> on) { super(on); }

    // the game has decided by now that a cape shows, and made room for armor
    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;FF)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/rendertype/RenderTypes;entitySolid(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/rendertype/RenderType;"), cancellable = true)
    private void vantage$wave(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState s, float yRot, float xRot, CallbackInfo ci) {
        if (!CapeWave.draws(s)) return;
        CapeWave.draw(pose, out, light, s, getParentModel());
        pose.popPose();
        ci.cancel();
    }
}
