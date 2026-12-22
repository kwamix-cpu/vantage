package vantix.system;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Appender;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AsyncAppender;
import org.apache.logging.log4j.core.config.AppenderRef;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.LoggerConfig;
import vantix.Vantix;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Writes the game's log from a thread of its own, so a line in it never makes the game wait for the disk or the console. */
public final class AsyncLog {
    private AsyncLog() {}

    private static final String NAME = "Vantix";
    /** Lines waiting to be written. When there are more, the game waits rather than lose any. */
    private static final int WAITING = 4096;

    public static void start() {
        try {
            if (!(LogManager.getContext(false) instanceof LoggerContext context)) return;
            Configuration config = context.getConfiguration();
            Set<LoggerConfig> loggers = new LinkedHashSet<>(config.getLoggers().values());
            loggers.add(config.getRootLogger());
            List<AsyncAppender> made = new ArrayList<>();
            for (LoggerConfig logger : loggers) {
                for (AppenderRef ref : List.copyOf(logger.getAppenderRefs())) {
                    Appender old = logger.getAppenders().get(ref.getRef());
                    if (old == null || old instanceof AsyncAppender) continue;
                    AsyncAppender async = AsyncAppender.newBuilder().setName(NAME + " " + made.size() + " " + ref.getRef()).setConfiguration(config)
                            .setAppenderRefs(new AppenderRef[] {AppenderRef.createAppenderRef(ref.getRef(), null, null)})
                            .setBlocking(true).setBufferSize(WAITING).build();
                    async.start();
                    config.addAppender(async);
                    logger.addAppender(async, ref.getLevel(), ref.getFilter());
                    logger.removeAppender(ref.getRef());
                    made.add(async);
                }
            }
            context.updateLoggers();
            // write what is still waiting when the game closes or crashes
            Runtime.getRuntime().addShutdownHook(new Thread(() -> made.forEach(AsyncAppender::stop), "Vantix log"));
        } catch (Throwable t) {
            Vantix.LOG.warn("The log stays on the game's thread", t);
        }
    }
}
