package vantix.perf;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Working out the shapes and facts of every block state while the game starts, on several threads instead of one after another. */
public final class StatesAtOnce {
    private static final int STEP = 128;

    /** The states waiting, while the game makes its blocks. Null the rest of the time. */
    private static volatile List<BlockBehaviour.BlockStateBase> waiting;

    private StatesAtOnce() {}

    /** ModernFix prepares them its own way, and Fixed Minecraft makes blocks in the middle of preparing others. */
    public static void collect() {
        FabricLoader mods = FabricLoader.getInstance();
        if (!mods.isModLoaded("modernfix") && !mods.isModLoaded("fixedminecraft")) waiting = new ArrayList<>(32768);
    }

    /** Whether this one is done later, with the others. */
    public static boolean later(BlockBehaviour.BlockStateBase state) {
        List<BlockBehaviour.BlockStateBase> list = waiting;
        if (list == null) return false;
        synchronized (list) {
            if (waiting != list) return false;
            list.add(state);
            return true;
        }
    }

    public static void work() {
        List<BlockBehaviour.BlockStateBase> list = waiting;
        if (list == null) return;
        synchronized (list) { waiting = null; }
        AtomicInteger next = new AtomicInteger();
        Throwable[] wrong = new Throwable[1];
        Runnable some = () -> {
            try {
                for (int from; (from = next.getAndAdd(STEP)) < list.size(); ) {
                    for (int i = from, to = Math.min(from + STEP, list.size()); i < to; i++) list.get(i).initCache();
                }
            } catch (Throwable t) {
                synchronized (wrong) { wrong[0] = t; }
            }
        };
        List<Thread> help = new ArrayList<>();
        for (int i = Math.min(Runtime.getRuntime().availableProcessors(), 8) - 1; i > 0; i--) {
            help.add(Thread.ofPlatform().daemon().name("Vantix block states " + i).start(some));
        }
        some.run();
        boolean interrupted = false;
        for (Thread t : help) {
            while (true) {
                try {
                    t.join();
                    break;
                } catch (InterruptedException e) {
                    interrupted = true;
                }
            }
        }
        if (interrupted) Thread.currentThread().interrupt();
        if (wrong[0] != null) throw new IllegalStateException("Couldn't prepare the block states", wrong[0]);
    }
}
