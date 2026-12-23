package vantix.vk;

import org.polyfrost.polydium.client.perf.GpuWaitMeter;
import vantix.perf.Engine;

/** How long the game waits for the graphics card, for the part of the engine that hides what's behind other things. */
public final class Waits {
    private Waits() {}

    private static final boolean ON = Engine.there();

    public static void begin() { if (ON) GpuWaitMeter.beginWait(); }

    public static void end() { if (ON) GpuWaitMeter.endWait(); }
}
