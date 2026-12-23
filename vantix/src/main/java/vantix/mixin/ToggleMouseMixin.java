package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.ToggleKeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Toggled sneaking or sprinting on a mouse button stays on after a menu, as it does on a key. */
@Mixin(ToggleKeyMapping.class)
public abstract class ToggleMouseMixin {
    // the first type is a key on the keyboard, under a different name from 26.3 on
    @ModifyExpressionValue(method = "shouldRestoreStateOnScreenClosed", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/InputConstants$Key;getType()Lcom/mojang/blaze3d/platform/InputConstants$Type;"))
    private InputConstants.Type vantix$anyButton(InputConstants.Type type) { return type == InputConstants.Type.MOUSE ? InputConstants.Type.values()[0] : type; }
}
