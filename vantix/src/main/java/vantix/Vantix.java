package vantix;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vantix.config.Looks;
import vantix.config.Settings;
import vantix.look.Corner;
import vantix.perf.Link;
import vantix.perf.Performance;
import vantix.perf.Walls;
import vantix.system.AsyncLog;
import vantix.system.GamePriority;
import vantix.ui.MenuScreen;

import java.util.function.UnaryOperator;

/** Vantix: more FPS, and every video setting on one screen. It works by itself, and with Vantage. */
public final class Vantix implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("Vantix");
    public static final String VERSION = FabricLoader.getInstance().getModContainer("vantix")
            .map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("dev");

    private static boolean tickFailed;

    @Override
    public void onInitializeClient() {
        AsyncLog.start();
        Settings.load();
        vantix.speed.Switches.keepTime = vantix.config.Prefs.Performance.KEEP_TIME::get;
        vantix.speed.Switches.easeOff = vantix.config.Prefs.Performance.EASE_OFF::get;
        vantix.speed.Switches.farMobs = vantix.config.Prefs.Performance.FAR_MOBS::get;
        Link.init();
        // Vantage opens Vantix's screen with this
        FabricLoader.getInstance().getObjectShare().put("vantix:screen", (UnaryOperator<Screen>) MenuScreen::new);
        vantix.compat.Hooks.afterWorld(() -> {
            Walls.frameDone();
            Corner.frame();
        });
        vantix.compat.Hooks.hud(Corner::draw);
        vantix.compat.Hooks.joined();
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            try {
                Performance.tick(mc);
            } catch (Throwable t) {
                if (!tickFailed) LOG.warn("Vantix's tick failed", t);
                tickFailed = true;
            }
        });
        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> {
            GamePriority.ask();
            Looks.Particles.find();
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> Settings.saveIfDirty());
    }
}
