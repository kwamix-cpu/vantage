package vantix.speed.mixin.rest;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.Idle;
import vantix.speed.Rests;
import vantix.speed.Stamped;

import java.util.function.BooleanSupplier;

/** A hopper with nothing to do doesn't look for something to do again until something near it changes. */
@Mixin(HopperBlockEntity.class)
abstract class HopperMixin extends BlockEntity implements Rests {
    @Shadow private long tickedGameTime;
    @Unique private Idle vantix$idle;
    /** Set while the hopper's own turn runs, and not when an item falls into it. */
    @Unique private boolean vantix$turn;
    @Unique private byte vantix$tries;

    private HopperMixin(BlockEntityType<?> type, BlockPos at, BlockState state) { super(type, at, state); }

    @Override
    public void vantix$woke(long last) {
        // it notes the time of each turn, for hoppers that push something into it
        tickedGameTime = last;
        if (vantix$idle != null && level != null) vantix$idle.awake(level);
    }

    @Inject(method = "setItem", at = @At("HEAD"))
    private void vantix$changed(int slot, ItemStack stack, CallbackInfo ci) { ((Stamped) this).vantix$touch(); }

    @WrapMethod(method = "pushItemsTick")
    private static void vantix$tick(Level level, BlockPos at, BlockState state, HopperBlockEntity hopper, Operation<Void> game) {
        HopperMixin h = (HopperMixin) (Object) hopper;
        h.vantix$turn = true;
        try {
            game.call(level, at, state, hopper);
        } finally {
            h.vantix$turn = false;
        }
    }

    @WrapMethod(method = "tryMoveItems")
    private static boolean vantix$move(Level level, BlockPos at, BlockState state, HopperBlockEntity hopper, BooleanSupplier take, Operation<Boolean> game) {
        HopperMixin h = (HopperMixin) (Object) hopper;
        if (level.isClientSide() || !h.vantix$turn || hopper.getClass() != HopperBlockEntity.class || !state.getValue(HopperBlock.ENABLED)) {
            boolean moved = game.call(level, at, state, hopper, take);
            if (moved) ((Stamped) hopper).vantix$touch();
            return moved;
        }
        if (h.vantix$idle != null) {
            // woken for something
            h.vantix$idle.awake(level);
            if (h.vantix$idle.still(level, hopper, state)) {
                h.vantix$idle.settle(level, hopper);
                return false;
            }
            h.vantix$idle = null;
        }
        // one that keeps finding things isn't worth the notes
        Idle before = h.vantix$tries > 0 ? Idle.of(level, at, hopper, state) : null;
        if (game.call(level, at, state, hopper, take)) {
            ((Stamped) hopper).vantix$touch();
            h.vantix$tries = 0;
            return true;
        }
        if (before != null) {
            Idle after = Idle.of(level, at, hopper, state);
            if (after != null && after.quiet(before)) h.vantix$idle = after;
        }
        if (h.vantix$tries < 1) h.vantix$tries++;
        return false;
    }
}
