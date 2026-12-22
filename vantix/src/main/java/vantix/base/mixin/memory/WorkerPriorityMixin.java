package vantix.base.mixin.memory;

import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;

/** Lets the thread that draws go before the ones that load and make chunks, when there aren't enough processor cores for all. */
@Mixin(Util.class)
abstract class WorkerPriorityMixin {
    @ModifyArg(method = "makeExecutor", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/ForkJoinPool;<init>(ILjava/util/concurrent/ForkJoinPool$ForkJoinWorkerThreadFactory;Ljava/lang/Thread$UncaughtExceptionHandler;Z)V"), index = 1)
    private static ForkJoinPool.ForkJoinWorkerThreadFactory vantix$after(ForkJoinPool.ForkJoinWorkerThreadFactory make) {
        return pool -> {
            ForkJoinWorkerThread worker = make.newThread(pool);
            worker.setPriority(Thread.NORM_PRIORITY - 1);
            return worker;
        };
    }
}
