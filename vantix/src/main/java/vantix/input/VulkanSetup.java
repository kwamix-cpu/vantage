package vantix.input;

import java.nio.IntBuffer;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.Pointer;
import org.lwjgl.vulkan.KHRPresentId;
import org.lwjgl.vulkan.KHRPresentWait;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VK11;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkDeviceCreateInfo;
import org.lwjgl.vulkan.VkExtensionProperties;
import org.lwjgl.vulkan.VkPhysicalDevice;
import org.lwjgl.vulkan.VkPhysicalDeviceFeatures2;
import org.lwjgl.vulkan.VkPhysicalDevicePresentIdFeaturesKHR;
import org.lwjgl.vulkan.VkPhysicalDevicePresentWaitFeaturesKHR;
import org.lwjgl.vulkan.VkSwapchainCreateInfoKHR;
import vantix.config.Prefs;

/** Switches on what the graphics card has for less delay, while the game sets Vulkan up. */
public final class VulkanSetup {
    private VulkanSetup() {}

    private static Set<String> added = Set.of();
    private static long next, names;
    private static int count;

    /** Before the device is made. What's added has to stay in memory until after that, so it goes on the caller's stack. */
    public static void device(VkPhysicalDevice card, VkDeviceCreateInfo info, MemoryStack stack) {
        added = Set.of();
        next = info.pNext();
        PointerBuffer asked = info.ppEnabledExtensionNames();
        names = asked == null ? 0 : asked.address();
        count = info.enabledExtensionCount();
        Set<String> can = extensions(card);
        // another mod for the same thing would tell the driver about each frame a second time
        if (!Pointer.BITS64 || FabricLoader.getInstance().isModLoaded("reflex") || FabricLoader.getInstance().isModLoaded("polyreflex")) can.retainAll(Set.of(Recordable.NAME));
        VkPhysicalDevicePresentIdFeaturesKHR ids = VkPhysicalDevicePresentIdFeaturesKHR.calloc(stack).sType(KHRPresentId.VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_PRESENT_ID_FEATURES_KHR);
        VkPhysicalDevicePresentWaitFeaturesKHR waits = VkPhysicalDevicePresentWaitFeaturesKHR.calloc(stack).sType(KHRPresentWait.VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_PRESENT_WAIT_FEATURES_KHR);
        long antiLag = Vk.struct(stack, AmdPacer.FEATURES, 24);
        VkPhysicalDeviceFeatures2 features = VkPhysicalDeviceFeatures2.calloc(stack).sType$Default();
        String idName = KHRPresentId.VK_KHR_PRESENT_ID_EXTENSION_NAME, waitName = KHRPresentWait.VK_KHR_PRESENT_WAIT_EXTENSION_NAME;
        if (can.contains(idName)) Vk.chain(features.address(), ids.address());
        if (can.contains(waitName)) Vk.chain(features.address(), waits.address());
        if (can.contains(AmdPacer.EXTENSION)) Vk.chain(features.address(), antiLag);
        VK11.vkGetPhysicalDeviceFeatures2(card, features);

        Set<String> use = new LinkedHashSet<>();
        if (ids.presentId() && can.contains(NvidiaPacer.EXTENSION)) {
            use.add(idName);
            use.add(NvidiaPacer.EXTENSION);
        } else if (MemoryUtil.memGetInt(antiLag + 16) != 0) {
            use.add(AmdPacer.EXTENSION);
        } else if (ids.presentId() && waits.presentWait()) {
            use.add(idName);
            use.add(waitName);
        } else if (can.contains(PastFrames.EXTENSION)) {
            use.add(PastFrames.EXTENSION);
        }
        if (Recordable.asked && can.contains(Recordable.NAME)) use.add(Recordable.NAME);

        Set<String> on = new HashSet<>();
        for (int i = 0; i < count; i++) on.add(MemoryUtil.memUTF8(asked.get(asked.position() + i)));
        if (use.contains(idName) && !on.contains(idName)) add(info, ids.address());
        if (use.contains(waitName) && !on.contains(waitName)) add(info, waits.address());
        if (use.contains(AmdPacer.EXTENSION) && !on.contains(AmdPacer.EXTENSION)) add(info, antiLag);
        PointerBuffer all = stack.mallocPointer(count + use.size());
        for (int i = 0; i < count; i++) all.put(asked.get(asked.position() + i));
        for (String name : use) if (!on.contains(name)) all.put(stack.UTF8(name));
        all.flip();
        info.ppEnabledExtensionNames(all);
        added = use;
    }

    private static void add(VkDeviceCreateInfo info, long struct) {
        MemoryUtil.memPutAddress(struct + 8, 0);
        Vk.chain(info.address(), struct);
    }

    /** Takes everything back out, for a driver that lists more than it can do. */
    public static boolean undo(VkDeviceCreateInfo info) {
        if (added.isEmpty()) return false;
        added = Set.of();
        info.pNext(next);
        info.ppEnabledExtensionNames(names == 0 ? null : MemoryUtil.memPointerBuffer(names, count));
        return true;
    }

    public static void beforeSwapchain(VkSwapchainCreateInfoKHR info, MemoryStack stack) {
        if (added.contains(NvidiaPacer.EXTENSION)) NvidiaPacer.prepare(info.address(), stack);
        if (recordable() && Prefs.Video.RECORDABLE.on()) Recordable.say(info, stack);
    }

    /** Whether the driver can be told to leave a borderless window one. */
    public static boolean recordable() { return added.contains(Recordable.NAME); }

    private static long made;

    public static void afterSwapchain(VkDevice device, long swapchain, int presentMode, MemoryStack stack) {
        if (made != device.address()) {
            made = device.address();
            Latency.start(pacer(device));
        }
        Latency.swapchain(device, swapchain, presentMode, stack);
    }

    private static Latency.Pacer pacer(VkDevice device) {
        if (!Pointer.BITS64 || FabricLoader.getInstance().isModLoaded("reflex") || FabricLoader.getInstance().isModLoaded("polyreflex")) return null;
        Latency.Pacer p = null;
        if (added.contains(NvidiaPacer.EXTENSION)) p = NvidiaPacer.make(device, added);
        else if (added.contains(AmdPacer.EXTENSION)) p = AmdPacer.make(device, added);
        return p != null ? p : QueuePacer.make(device, added);
    }

    private static Set<String> extensions(VkPhysicalDevice card) {
        Set<String> all = new HashSet<>();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer n = stack.callocInt(1);
            if (VK10.vkEnumerateDeviceExtensionProperties(card, (String) null, n, null) != VK10.VK_SUCCESS) return all;
            VkExtensionProperties.Buffer list = VkExtensionProperties.calloc(n.get(0));
            try {
                if (VK10.vkEnumerateDeviceExtensionProperties(card, (String) null, n, list) >= 0)
                    for (int i = 0; i < n.get(0); i++) all.add(list.get(i).extensionNameString());
            } finally {
                list.free();
            }
        }
        return all;
    }
}
