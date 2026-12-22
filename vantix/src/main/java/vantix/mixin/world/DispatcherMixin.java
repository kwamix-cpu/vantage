package vantix.mixin.world;

import net.minecraft.server.level.ChunkTaskDispatcher;
import net.minecraft.server.level.ChunkTaskPriorityQueue;
import net.minecraft.util.thread.PriorityConsecutiveExecutor;
import net.minecraft.util.thread.StrictQueue;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.world.gen.Workers;

import java.util.concurrent.Executor;

@Mixin(ChunkTaskDispatcher.class)
public abstract class DispatcherMixin implements Workers {
    @Shadow @Final private PriorityConsecutiveExecutor dispatcher;
    @Shadow protected boolean sleeping;
    @Unique private Executor vantix$pool;
    @Unique private int vantix$most;
    @Unique private Runnable vantix$idle;
    /** Changed only by the dispatcher itself. */
    @Unique private volatile int vantix$running;

    @Shadow protected abstract void pollTask();

    @Inject(method = "<init>", at = @At("RETURN"))
    private void vantix$pool(net.minecraft.util.thread.TaskScheduler<Runnable> one, Executor pool, CallbackInfo ci) { vantix$pool = pool; }

    @Override public void vantix$workers(int most) { vantix$most = most; }

    @Override public void vantix$whenIdle(Runnable run) { vantix$idle = run; }

    @Inject(method = "popTasks", at = @At("RETURN"))
    private void vantix$idle(CallbackInfoReturnable<ChunkTaskPriorityQueue.TasksForChunk> cir) {
        if (vantix$idle != null && cir.getReturnValue() == null) vantix$idle.run();
    }

    @Inject(method = "hasWork", at = @At("HEAD"), cancellable = true)
    private void vantix$hasWork(CallbackInfoReturnable<Boolean> cir) { if (vantix$running > 0) cir.setReturnValue(true); }

    @Inject(method = "popTasks", at = @At("HEAD"), cancellable = true)
    private void vantix$full(CallbackInfoReturnable<ChunkTaskPriorityQueue.TasksForChunk> cir) {
        if (vantix$most > 0 && vantix$running >= vantix$most) cir.setReturnValue(null);
    }

    @Inject(method = "scheduleForExecution", at = @At("HEAD"), cancellable = true)
    private void vantix$start(ChunkTaskPriorityQueue.TasksForChunk tasks, CallbackInfo ci) {
        if (vantix$most == 0) return;
        ci.cancel();
        vantix$running++;
        vantix$pool.execute(() -> {
            try {
                for (Runnable r : tasks.tasks()) r.run();
            } finally {
                dispatcher.schedule(new StrictQueue.RunnableWithPriority(1, () -> {
                    vantix$running--;
                    if (sleeping) {
                        sleeping = false;
                        pollTask();
                    }
                }));
            }
        });
        pollTask();
    }
}
