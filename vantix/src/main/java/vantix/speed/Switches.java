package vantix.speed;

import java.util.function.BooleanSupplier;

/** The game speed parts with a switch in the menu. Vantix's settings are put in here when it starts. */
public final class Switches {
    private Switches() {}

    public static BooleanSupplier keepTime = () -> true, easeOff = () -> false, farMobs = () -> false;
}
