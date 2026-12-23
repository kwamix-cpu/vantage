package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.LevelRenderer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** With nothing glowing, the full-screen picture that glowing outlines are drawn on isn't cleared or laid over the world. */
@Mixin(LevelRenderer.class)
public abstract class NoOutlinesMixin {
    @Unique private boolean vantix$outlines;

    @ModifyExpressionValue(method = "renderLevel", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/state/LevelRenderState;haveGlowingEntities:Z", opcode = Opcodes.GETFIELD))
    private boolean vantix$any(boolean any) { return vantix$outlines = any; }

    @ModifyExpressionValue(method = {"method_62214", "doEntityOutline"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;shouldShowEntityOutlines()Z"))
    private boolean vantix$needed(boolean show) { return show && vantix$outlines; }
}
