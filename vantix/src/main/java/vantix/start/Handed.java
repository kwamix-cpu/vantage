package vantix.start;

import java.util.function.BooleanSupplier;

/** Tells the engine whether this start is with its Vulkan. It asks before its mixins are looked at. */
public final class Handed implements BooleanSupplier {
    @Override public boolean getAsBoolean() { return Graphics.ours() && Fits.engine(); }
}
