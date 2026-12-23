package vantix.start;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.backend.vulkan.VulkanBackend;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.PreferredGraphicsApi;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import vantix.still.Shaders;

/** What the player is asked and told about Vulkan and OpenGL. Each of it only once. */
public final class Ask {
    private Ask() {}

    private static final String LATER = "\n\nYou can switch anytime in Video Settings.";

    /** Whether it was tried out if Vulkan can be used, and why not. */
    private static boolean tried;
    private static @Nullable String reason;
    /** Whether to ask when there's a chance. */
    private static boolean ask, askShaders;

    /** Whether Vulkan can be used was tried out. */
    public static void tried(@Nullable String why) {
        tried = true;
        reason = why;
    }

    /** Why there's no Vulkan here, for the option's explanation. */
    public static Component why(Component about) {
        return reason == null ? about : CommonComponents.joinLines(about, CommonComponents.EMPTY, Component.literal("Not available here: " + reason).withStyle(ChatFormatting.RED));
    }

    /**
     * Before there's a window. Trying Vulkan out later can break OpenGL with some drivers. It could take the whole
     * program down too, so it's written down first and not tried again when that happened.
     */
    public static void prepare(PreferredGraphicsApi set) {
        if (set == PreferredGraphicsApi.VULKAN || Graphics.failed() || !Boolean.TRUE.equals(Graphics.able()) || Graphics.is("trying")) return;
        ask = !Graphics.is("asked") && !Iris.lost();
        askShaders = Iris.VULKAN && Iris.picked() && !Graphics.is("askedShaders");
        if (!ask && !askShaders) return;
        if (!tried) {
            Graphics.put("trying", "true");
            try {
                var not = VulkanBackend.checkBackendAvailable();
                tried(not == null ? null : not.getMessage());
            } catch (RuntimeException | LinkageError e) {
                tried(e.toString());
            }
            Graphics.put("trying", null);
        }
        if (reason != null) ask = askShaders = false;
    }

    public static boolean vulkan() { return "Vulkan".equalsIgnoreCase(RenderSystem.getDevice().getDeviceInfo().backendName()); }

    public static void loaded() {
        boolean vulkan = vulkan();
        Graphics.loaded(vulkan);
        Expected.now(vulkan);
        if (vulkan) ask = askShaders = false;
        if (ask || askShaders || Expected.news) ClientTickEvents.END_CLIENT_TICK.register(Ask::tick);
    }

    public static void tick(Minecraft mc) {
        if (!ask && !askShaders && !Expected.news) return;
        Screen on = mc.gui.screen();
        if (mc.gui.overlay() != null) return;
        if (askShaders && Iris.on() && on instanceof TitleScreen) {
            shaders(mc, on);
        } else if (mc.player != null && on == null) {
            if (Expected.news) tell(mc);
            else if (ask) {
                ask = false;
                Graphics.put("asked", "true");
                question(mc, null, "Try Vulkan with Vantix", "Minecraft can draw with Vulkan, and Vantix makes that even faster.\n\n§lIt's very likely that you get more FPS with it.§r" + LATER, false);
            }
        }
    }

    /** Whether to offer Vulkan in the shader menu. */
    public static boolean offers() { return Iris.VULKAN && tried && reason == null && !vulkan() && Boolean.TRUE.equals(Graphics.able()) && !Graphics.failed(); }

    public static void shaders(Minecraft mc, Screen from) {
        ask = askShaders = false;
        Graphics.put("asked", "true");
        Graphics.put("askedShaders", "true");
        question(mc, from, "Shaders work with Vulkan", "They don't need OpenGL anymore. Your packs and their settings stay the same." + LATER, true);
    }

    private static void question(Minecraft mc, @Nullable Screen from, String title, String text, boolean shaders) {
        mc.gui.setScreen(new ConfirmScreen(yes -> {
            if (yes) {
                if (shaders) Expected.shaders();
                pick(mc, PreferredGraphicsApi.VULKAN);
            }
            mc.gui.setScreen(from);
        }, Component.literal(title), Component.literal(text + "\n\n§eIt's used from the next start of the game on."), Component.literal("Use Vulkan"), Component.literal("Not now")));
    }

    private static void pick(Minecraft mc, PreferredGraphicsApi api) {
        mc.options.preferredGraphicsBackend().set(api);
        mc.options.save();
    }

    private static void tell(Minecraft mc) {
        Expected.news = false;
        if (!vulkan()) {
            mc.gui.setScreen(new AlertScreen(() -> mc.gui.setScreen(null), Component.literal("Switched to OpenGL"),
                    Component.literal(Graphics.failed() ? "Vulkan didn't work the last time, so the game uses OpenGL again." + LATER : "The game uses OpenGL now and not Vulkan." + LATER), CommonComponents.GUI_OK, true));
            return;
        }
        String text = !Expected.forShaders ? "The game uses Vulkan now, which usually gives more FPS."
                : Shaders.inUse() ? "The game and your shaders use Vulkan now." : "The game uses Vulkan now, but your shaders didn't load. A newer graphics driver may help.";
        mc.gui.setScreen(new ConfirmScreen(ok -> {
            if (!ok) pick(mc, PreferredGraphicsApi.OPENGL);
            mc.gui.setScreen(null);
        }, Component.literal("Switched to Vulkan"), Component.literal(text + "\n\nIf something looks wrong you can go back to OpenGL, here or in Video Settings. That's from the next start on."),
                CommonComponents.GUI_OK, Component.literal("Back to OpenGL")));
    }
}
