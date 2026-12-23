package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import it.unimi.dsi.fastutil.ints.Int2IntFunction;
import net.minecraft.client.renderer.blockentity.BrightnessCombiner;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import vantix.draw.Lit;

/** Both halves of a big chest have the light of the brighter one. */
@Mixin(BrightnessCombiner.class)
public abstract class DoubleLightMixin {
    @WrapMethod(method = "acceptDouble(Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/level/block/entity/BlockEntity;)Lit/unimi/dsi/fastutil/ints/Int2IntFunction;")
    private Int2IntFunction vantix$brighter(BlockEntity one, BlockEntity other, Operation<Int2IntFunction> work) {
        return own -> ((Lit) one).vantix$both().get(() -> work.call(one, other).get(own));
    }
}
