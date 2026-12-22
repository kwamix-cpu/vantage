package vantix.speed.mixin.lag;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.speed.Lag;

/** How much of a block is mined each tick. A block that breaks at once still does, and no other starts to. */
@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class MineMixin {
    @ModifyReturnValue(method = "getDestroyProgress", at = @At("RETURN"))
    private float vantix$faster(float part, Player who, BlockGetter level, BlockPos at) {
        return part > 0 && part < 1 && Lag.slow() && who instanceof ServerPlayer ? Lag.progress(part) : part;
    }
}
