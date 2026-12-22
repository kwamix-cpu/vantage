package vantix.mixin.world;

import net.minecraft.server.level.ChunkMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import vantix.world.gen.Farther;

@Mixin(ChunkMap.class)
abstract class ViewLimitMixin {
    @ModifyConstant(method = "setServerViewDistance", constant = @Constant(intValue = 32))
    private int vantix$farther(int most) { return Farther.MOST; }
}
