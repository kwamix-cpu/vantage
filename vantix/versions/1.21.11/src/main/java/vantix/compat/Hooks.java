package vantix.compat;

/** Fabric's events whose names differ between Minecraft versions. */
public final class Hooks {
    private Hooks() {}

    /** Runs after the world is drawn and before menus. */
    public static void afterWorld(Runnable r) {
        net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.END_MAIN.register(context -> r.run());
    }
}
