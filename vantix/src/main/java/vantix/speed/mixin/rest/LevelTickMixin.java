package vantix.speed.mixin.rest;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.speed.Bed;
import vantix.speed.Idle;
import vantix.speed.Watched;

import java.util.List;

/** Runs all furnaces, hoppers and so on, and passes over those with nothing to do. */
@Mixin(Level.class)
abstract class LevelTickMixin implements Watched {
    @Shadow @Final protected List<TickingBlockEntity> blockEntityTickers;
    @Shadow @Final private List<TickingBlockEntity> pendingBlockEntityTickers;
    @Shadow private boolean tickingBlockEntities;

    @org.spongepowered.asm.mixin.Unique private final Idle.Watch vantix$blocks = new Idle.Watch();

    @Shadow public abstract TickRateManager tickRateManager();

    @Shadow public abstract boolean shouldTickBlocksAt(BlockPos pos);

    @Override public Idle.Watch vantix$blocks() { return vantix$blocks; }

    @WrapMethod(method = "tickBlockEntities")
    private void vantix$run(Operation<Void> game) {
        tickingBlockEntities = true;
        List<TickingBlockEntity> all = blockEntityTickers;
        if (!pendingBlockEntityTickers.isEmpty()) {
            all.addAll(pendingBlockEntityTickers);
            pendingBlockEntityTickers.clear();
        }
        boolean run = tickRateManager().runsNormally();
        long now = ((Level) (Object) this).getGameTime();
        int kept = 0, n = all.size();
        for (int i = 0; i < n; i++) {
            TickingBlockEntity t = all.get(i);
            if (!(t instanceof Bed b) || !run || !b.vantix$asleep(now)) {
                if (t.isRemoved()) continue;
                if (run && shouldTickBlocksAt(t.getPos())) t.tick();
            }
            if (kept != i) all.set(kept, t);
            kept++;
        }
        if (kept < n) all.subList(kept, n).clear();
        tickingBlockEntities = false;
    }
}
