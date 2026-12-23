package vantix.input;

import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.EXTFullScreenExclusive;
import org.lwjgl.vulkan.VkSurfaceFullScreenExclusiveInfoEXT;
import org.lwjgl.vulkan.VkSwapchainCreateInfoKHR;

import java.util.Collection;

/**
 * On Windows the graphics driver may give a borderless game the screen to itself without saying so, and Discord and others
 * that record the screen see it stand still then. It can be told not to.
 */
public final class Recordable {
    private Recordable() {}

    static final String NAME = EXTFullScreenExclusive.VK_EXT_FULL_SCREEN_EXCLUSIVE_EXTENSION_NAME;
    private static final String NEEDS = "VK_KHR_get_surface_capabilities2";
    static boolean asked;

    /** What Vulkan has to be started with for that, or null when it can't. */
    public static String needs(Collection<String> can) {
        asked = System.getProperty("os.name", "").startsWith("Windows") && can.contains(NEEDS);
        return asked ? NEEDS : null;
    }

    static void say(VkSwapchainCreateInfoKHR info, MemoryStack stack) {
        Vk.chain(info.address(), VkSurfaceFullScreenExclusiveInfoEXT.calloc(stack).sType$Default().fullScreenExclusive(EXTFullScreenExclusive.VK_FULL_SCREEN_EXCLUSIVE_DISALLOWED_EXT).address());
    }
}
