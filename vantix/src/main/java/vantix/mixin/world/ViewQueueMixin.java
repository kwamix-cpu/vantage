package vantix.mixin.world;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ChunkTaskPriorityQueue;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.world.gen.Farther;

/** Nearer chunks come first, and there has to be a place in line for each distance. */
@Mixin(ChunkTaskPriorityQueue.class)
abstract class ViewQueueMixin {
    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "FIELD", target = "Lnet/minecraft/server/level/ChunkLevel;MAX_LEVEL:I", opcode = Opcodes.GETSTATIC))
    private static int vantix$places(int levels) { return Math.max(levels, Farther.MOST + 2); }
}
