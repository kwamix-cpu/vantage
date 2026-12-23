package vantix.start;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.polyfrost.polydium.vulkan.VulkanActive;
import vantix.vulkan.Gpu;

import java.util.List;

/** The option for Vulkan and OpenGL, and what the player is asked and told about them. Each of it only once. */
public final class Ask {
    private Ask() {}

    private static final String LATER = "\n\nYou can switch anytime in Video Settings.";
    private static final String STARTED = Graphics.api();

    /** The option that newer versions of the game have. */
    public static final OptionInstance<String> OPTION = new OptionInstance<>("Graphics API", api -> Tooltip.create(about(api)),
            (name, api) -> Component.literal(switch (api) {
                case "vulkan" -> "Prefer Vulkan";
                case "opengl" -> "Prefer OpenGL";
                default -> "Default";
            }), new OptionInstance.Enum<>(List.of("default", "opengl", "vulkan"), Codec.STRING), STARTED, Graphics::api);

    private static Component about(String api) {
        var text = Component.empty();
        if (!api.equals(STARTED)) text.append("Used from the next start of the game on.\n\n");
        text.append("What the game draws with. Vulkan usually gives more FPS, OpenGL works with every mod.");
        String not = Graphics.not() != null ? Graphics.not() : reason;
        if (api.equals("vulkan") && not != null) text.append("\n\n").append(Component.literal("Not available here: " + not).withStyle(ChatFormatting.RED));
        else if (api.equals("vulkan") && Iris.on()) text.append("\n\n").append(Component.literal("Iris shaders need OpenGL and are off with Vulkan.").withStyle(ChatFormatting.YELLOW));
        return text;
    }

    /** Why it couldn't be used when it was tried. */
    private static @Nullable String reason;
    private static boolean ask;

    /**
     * Before there's a window. Trying Vulkan out later can break OpenGL with some drivers. It could take the whole
     * program down too, so it's written down first and not tried again when that happened.
     */
    public static void prepare() {
        if (Graphics.ours() || Graphics.not() != null || Graphics.failed() || !Boolean.TRUE.equals(Graphics.able()) || Graphics.is("trying") || Graphics.is("asked") || Iris.lost()) return;
        Graphics.put("trying", "true");
        reason = Gpu.fits();
        Graphics.put("trying", null);
        ask = reason == null;
    }

    /** The graphics card for our own Vulkan, right before the window is made. False when it's OpenGL after all. */
    public static boolean open() {
        reason = Gpu.open();
        if (reason != null) Graphics.LOG.warn("No Vulkan here, so it's OpenGL: {}", reason);
        String to = Graphics.started(reason == null, Gpu.slower(), Gpu.name());
        if (to != null) {
            // nobody has seen it with Vulkan
            Graphics.changed = false;
            instead(to);
            Gpu.shut();
        }
        if (!Gpu.chosen()) Graphics.starting(false);
        return Gpu.chosen();
    }

    private static void instead(String to) {
        Graphics.insteadOfVulkan(to);
        OPTION.set(to);
    }

    public static boolean vulkan() { return "Vulkan".equalsIgnoreCase(RenderSystem.getDevice().getBackendName()); }

    /** The engine's Vulkan chooses the card by itself, so that's only known when it's there. */
    public static void started() {
        if (!Graphics.ours() || Graphics.own()) return;
        boolean vulkan = vulkan();
        String to = Graphics.started(vulkan, vulkan && VulkanActive.integrated, RenderSystem.getDevice().getRenderer());
        if (to != null) instead(to);
    }

    public static void loaded() {
        boolean vulkan = vulkan();
        Graphics.loaded(vulkan);
        Expected.now(vulkan);
        if (ask || Expected.news) ClientTickEvents.END_CLIENT_TICK.register(Ask::tick);
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null || mc.screen != null || mc.getOverlay() != null) return;
        if (Expected.news) tell(mc);
        else if (ask) {
            ask = false;
            Graphics.put("asked", "true");
            mc.setScreen(new ConfirmScreen(yes -> {
                if (yes) OPTION.set("vulkan");
                mc.setScreen(null);
            }, Component.literal("Try Vulkan with Vantix"), Component.literal("Vantix brings Vulkan to this version of Minecraft, and it works with most mods.\n\n§lIt's very likely that you get more FPS with it.§r" + LATER
                    + "\n\n§eIt's used from the next start of the game on."), Component.literal("Use Vulkan"), Component.literal("Not now")));
        }
    }

    private static void tell(Minecraft mc) {
        Expected.news = false;
        if (!vulkan()) {
            mc.setScreen(new AlertScreen(() -> mc.setScreen(null), Component.literal("Switched to OpenGL"),
                    Component.literal(Graphics.failed() ? "Vulkan didn't work the last time, so the game uses OpenGL again." + LATER : "The game uses OpenGL now and not Vulkan." + LATER), CommonComponents.GUI_OK, true));
            return;
        }
        mc.setScreen(new ConfirmScreen(ok -> {
            if (!ok) OPTION.set("opengl");
            mc.setScreen(null);
        }, Component.literal("Switched to Vulkan"), Component.literal("The game uses Vulkan now, which usually gives more FPS."
                + "\n\nIf something looks wrong you can go back to OpenGL, here or in Video Settings. That's from the next start on."),
                CommonComponents.GUI_OK, Component.literal("Back to OpenGL")));
    }
}
