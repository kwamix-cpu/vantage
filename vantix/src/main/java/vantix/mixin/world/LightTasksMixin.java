package vantix.mixin.world;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ChunkTaskDispatcher;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.util.thread.ConsecutiveExecutor;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.world.gen.Workers;
import vantix.world.light.Changed;

/**
 * The game hands every changed block to the light thread as a task of its own. Here changes in the same chunk go together
 * until the light thread gets to them, so an explosion is a few tasks instead of hundreds.
 */
@Mixin(ThreadedLevelLightEngine.class)
abstract class LightTasksMixin extends LevelLightEngine {
    /** For each chunk, its task that is still waiting. Guarded by itself, and so are the blocks of those tasks. */
    @Unique private final Long2ObjectOpenHashMap<Changed> vantix$waiting = new Long2ObjectOpenHashMap<>();

    private LightTasksMixin(LightChunkGetter chunks, boolean block, boolean sky) { super(chunks, block, sky); }

    @Shadow @Final private ChunkTaskDispatcher taskDispatcher;

    @Shadow @Final private ConsecutiveExecutor consecutiveExecutor;

    @Shadow @Final private ObjectList<?> lightTasks;

    @Shadow public abstract void tryScheduleUpdate();

    @Unique
    private static long vantix$chunk(int x, int z) { return x & 0xFFFFFFFFL | (long) z << 32; }

    @Inject(method = "checkBlock", at = @At("HEAD"), cancellable = true)
    private void vantix$join(BlockPos pos, CallbackInfo ci, @Share("task") LocalRef<Changed> task) {
        long chunk = vantix$chunk(pos.getX() >> 4, pos.getZ() >> 4);
        synchronized (vantix$waiting) {
            Changed c = vantix$waiting.get(chunk);
            if (c != null) ci.cancel();
            else {
                vantix$waiting.put(chunk, c = new Changed(chunk, this::vantix$look));
                task.set(c);
            }
            c.blocks.add(pos.asLong());
        }
    }

    @ModifyArg(method = "checkBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ThreadedLevelLightEngine;addTask(IILnet/minecraft/server/level/ThreadedLevelLightEngine$TaskType;Ljava/lang/Runnable;)V"))
    private Runnable vantix$task(Runnable single, @Share("task") LocalRef<Changed> task) { return task.get(); }

    /**
     * The game waits for its main thread to ask for light again, which can take a whole tick. Here light is
     * also worked out once the last waiting task has been handed over.
     */
    @Inject(method = "<init>", at = @At("RETURN"))
    private void vantix$soon(CallbackInfo ci) {
        if ((Object) taskDispatcher instanceof Workers w) w.vantix$whenIdle(this::tryScheduleUpdate);
    }

    /** While a run is still going nothing can ask for the next one, so what came in meanwhile is looked for when it's over. */
    @Inject(method = "runUpdate", at = @At("RETURN"))
    private void vantix$again(CallbackInfo ci) { if (!lightTasks.isEmpty()) consecutiveExecutor.schedule(this::tryScheduleUpdate); }

    @Unique
    private void vantix$look(Changed c) {
        synchronized (vantix$waiting) {
            vantix$waiting.remove(c.chunk, c);
        }
        // nothing is added to it any more now
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < c.blocks.size(); i++) super.checkBlock(pos.set(c.blocks.getLong(i)));
    }

    /** Anything else that's asked for a chunk has to happen before the changes that come after it. */
    @Inject(method = "addTask(IILjava/util/function/IntSupplier;Lnet/minecraft/server/level/ThreadedLevelLightEngine$TaskType;Ljava/lang/Runnable;)V", at = @At("HEAD"))
    private void vantix$apart(CallbackInfo ci, @Local(argsOnly = true, ordinal = 0) int x, @Local(argsOnly = true, ordinal = 1) int z, @Local(argsOnly = true) Runnable task) {
        if (task instanceof Changed) return;
        synchronized (vantix$waiting) {
            vantix$waiting.remove(vantix$chunk(x, z));
        }
    }
}
