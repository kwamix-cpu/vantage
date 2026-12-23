package vantix.perf;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/** Work at the very start of the game that nothing needs yet, done on a thread beside it. */
public final class StartBeside {
    private static volatile CompletableFuture<Void> report;

    private StartBeside() {}

    public static <T> CompletableFuture<T> run(String name, Supplier<T> work) {
        CompletableFuture<T> done = new CompletableFuture<>();
        Thread.ofPlatform().daemon().name("Vantix " + name).start(() -> {
            try {
                done.complete(work.get());
            } catch (Throwable t) {
                done.completeExceptionally(t);
            }
        });
        return done;
    }

    public static void report(Runnable load) {
        report = run("crash report", () -> {
            load.run();
            return null;
        });
    }

    /** Waits for the crash report's classes, so they're there if something goes wrong from here on. */
    public static void reportReady() {
        CompletableFuture<Void> r = report;
        report = null;
        if (r != null) r.join();
    }
}
