package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

import java.util.concurrent.locks.ReentrantLock;

/** Vantix works out blocks on all cores at the start. FerriteCore's own part of that can only do one at a time. */
@Pseudo
@Mixin(targets = "malte0811.ferritecore.impl.BlockStateCacheImpl", remap = false)
public abstract class FerriteTurnsMixin {
    @Unique private static final ReentrantLock vantix$turn = new ReentrantLock();

    @WrapMethod(method = "deduplicateCachePost", require = 0)
    private static void vantix$turns(BlockBehaviour.BlockStateBase state, Operation<Void> share) {
        vantix$turn.lock();
        try {
            share.call(state);
        } finally {
            vantix$turn.unlock();
        }
    }
}
