package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.WorldBorderRenderer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The world border is drawn a hundredth of a block further in, so it doesn't flicker against blocks right at the edge. */
@Mixin(WorldBorderRenderer.class)
public abstract class BorderEdgeMixin {
    private static final String STATE = "Lnet/minecraft/client/renderer/state/level/WorldBorderRenderState;";

    @ModifyExpressionValue(method = {"rebuildWorldBorderBuffer", "shouldRebuildWorldBorderBuffer"}, at = {
            @At(value = "FIELD", target = STATE + "minX:D", opcode = Opcodes.GETFIELD), @At(value = "FIELD", target = STATE + "minZ:D", opcode = Opcodes.GETFIELD)})
    private double vantix$low(double at) { return at + 0.01; }

    @ModifyExpressionValue(method = {"rebuildWorldBorderBuffer", "shouldRebuildWorldBorderBuffer"}, at = {
            @At(value = "FIELD", target = STATE + "maxX:D", opcode = Opcodes.GETFIELD), @At(value = "FIELD", target = STATE + "maxZ:D", opcode = Opcodes.GETFIELD)})
    private double vantix$high(double at) { return at - 0.01; }
}
