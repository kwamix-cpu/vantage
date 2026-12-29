package vantage.mixin;

import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.badge.CapeWave;
import vantage.badge.Wings;
import vantage.badge.WingsLayer;

/** Players can have wings on their back (see {@link Wings}), and verified ones a cape that waves ({@link CapeWave}). */
@Mixin(AvatarRenderer.class)
public abstract class WingsMixin extends LivingEntityRenderer<LivingEntity, AvatarRenderState, PlayerModel> {
    private WingsMixin(EntityRendererProvider.Context c, PlayerModel m, float shadow) { super(c, m, shadow); }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void vantage$wings(EntityRendererProvider.Context c, boolean slim, CallbackInfo ci) { addLayer(new WingsLayer(this)); }

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void vantage$wingsOf(net.minecraft.world.entity.Avatar who, AvatarRenderState s, float part, CallbackInfo ci) {
        ((Wings.Wearer) s).vantage$wings(Wings.of(who));
        ((CapeWave.Wearer) s).vantage$waves(CapeWave.of(who.getUUID()));
    }
}
