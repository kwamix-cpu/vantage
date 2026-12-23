package vantix.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.compat.Mc;

/** After a screen closes, the game looks which keys are still held. It forgot the mouse buttons. */
@Mixin(KeyMapping.class)
public abstract class HeldButtonsMixin {
    @Shadow @Final private static Map<String, KeyMapping> ALL;
    @Shadow protected InputConstants.Key key;

    @Inject(method = "restoreToggleStatesOnScreenClosed", at = @At("HEAD"))
    private static void vantix$held(CallbackInfo ci) {
        for (KeyMapping key : ALL.values()) {
            InputConstants.Key at = ((HeldButtonsMixin) (Object) key).key;
            if (at.getType() == InputConstants.Type.MOUSE) key.setDown(Mc.held(at.getValue()));
        }
    }
}
