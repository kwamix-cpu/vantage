package vantix.vulkan;

import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFWVulkan;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.Platform;
import org.lwjgl.util.vma.Vma;
import org.lwjgl.util.vma.VmaAllocatorCreateInfo;
import org.lwjgl.util.vma.VmaVulkanFunctions;
import org.lwjgl.vulkan.EXTMultiDraw;
import org.lwjgl.vulkan.KHRPortabilityEnumeration;
import org.lwjgl.vulkan.KHRPortabilitySubset;
import org.lwjgl.vulkan.KHRSurface;
import org.lwjgl.vulkan.KHRSwapchain;
import org.lwjgl.vulkan.KHRSynchronization2;
import org.lwjgl.vulkan.KHRTimelineSemaphore;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VK11;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkApplicationInfo;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkDeviceCreateInfo;
import org.lwjgl.vulkan.VkDeviceQueueCreateInfo;
import org.lwjgl.vulkan.VkExtensionProperties;
import org.lwjgl.vulkan.VkFormatProperties;
import org.lwjgl.vulkan.VkInstance;
import org.lwjgl.vulkan.VkInstanceCreateInfo;
import org.lwjgl.vulkan.VkPhysicalDevice;
import org.lwjgl.vulkan.VkPhysicalDeviceFeatures;
import org.lwjgl.vulkan.VkPhysicalDeviceFeatures2;
import org.lwjgl.vulkan.VkPhysicalDeviceLimits;
import org.lwjgl.vulkan.VkPhysicalDeviceMultiDrawFeaturesEXT;
import org.lwjgl.vulkan.VkPhysicalDeviceMultiDrawPropertiesEXT;
import org.lwjgl.vulkan.VkPhysicalDevicePortabilitySubsetFeaturesKHR;
import org.lwjgl.vulkan.VkPhysicalDeviceProperties;
import org.lwjgl.vulkan.VkPhysicalDeviceProperties2;
import org.lwjgl.vulkan.VkPhysicalDeviceSynchronization2Features;
import org.lwjgl.vulkan.VkPhysicalDeviceTimelineSemaphoreFeatures;
import org.lwjgl.vulkan.VkQueue;
import org.lwjgl.vulkan.VkQueueFamilyProperties;
import vantix.Vantix;
import vantix.input.Recordable;
import vantix.input.VulkanSetup;

import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The graphics card, opened for drawing. Nearly everything here is from the first version of Vulkan, so that old cards
 * do as well. The few newer things are only used where they are.
 */
final class Card implements AutoCloseable {
    final VkInstance instance;
    final VkPhysicalDevice physical;
    final VkDevice device;
    final VkQueue queue;
    /** The kind of queue used: one that draws and can put pictures on the screen. */
    final int family;
    /** Where buffers and textures get their memory. */
    final long memory;

    final String name, vendor, driver, version;
    final boolean integrated;
    final boolean sync2, manyDraws, fans, wireframe, logic, bigPoints;
    final int maxDraws, maxTexture, uniformStep, texelStep, uniformRange, movingUniforms, copyStep;
    final float anisotropy, tick;
    final boolean timer;
    final Set<String> extensions;

    static final class Unable extends Exception {
        Unable(String why) { super(why); }
    }

    /** Opens the best card there is. Throws when there's none that can do what the game needs. */
    static Card open() throws Unable {
        if (!GLFWVulkan.glfwVulkanSupported()) throw new Unable("there's no Vulkan driver");
        VkInstance instance = instance();
        try {
            return new Card(instance, best(instance));
        } catch (Unable | RuntimeException e) {
            VK10.vkDestroyInstance(instance, null);
            throw e;
        }
    }

    private static VkInstance instance() throws Unable {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer needed = GLFWVulkan.glfwGetRequiredInstanceExtensions();
            if (needed == null) throw new Unable("the window system can't show pictures of Vulkan");
            IntBuffer n = stack.callocInt(1);
            Answer.check(VK10.vkEnumerateInstanceExtensionProperties((String) null, n, null), "What Vulkan can do");
            Set<String> can = new HashSet<>();
            VkExtensionProperties.Buffer all = VkExtensionProperties.calloc(n.get(0));
            try {
                VK10.vkEnumerateInstanceExtensionProperties((String) null, n, all);
                for (int i = 0; i < n.get(0); i++) can.add(all.get(i).extensionNameString());
            } finally {
                all.free();
            }
            boolean mac = Platform.get() == Platform.MACOSX && can.contains(KHRPortabilityEnumeration.VK_KHR_PORTABILITY_ENUMERATION_EXTENSION_NAME);
            String recordable = Recordable.needs(can);
            PointerBuffer names = stack.mallocPointer(needed.remaining() + 2);
            names.put(needed);
            if (recordable != null) names.put(stack.ASCII(recordable));
            if (mac) names.put(stack.ASCII(KHRPortabilityEnumeration.VK_KHR_PORTABILITY_ENUMERATION_EXTENSION_NAME));
            names.flip();
            VkApplicationInfo about = VkApplicationInfo.calloc(stack).sType$Default()
                    .pApplicationName(stack.UTF8("Minecraft Java Edition")).pEngineName(stack.UTF8("Vantix")).apiVersion(VK12.VK_API_VERSION_1_2);
            VkInstanceCreateInfo info = VkInstanceCreateInfo.calloc(stack).sType$Default().pApplicationInfo(about).ppEnabledExtensionNames(names);
            if (mac) info.flags(KHRPortabilityEnumeration.VK_INSTANCE_CREATE_ENUMERATE_PORTABILITY_BIT_KHR);
            PointerBuffer out = stack.mallocPointer(1);
            Answer.check(VK10.vkCreateInstance(info, null, out), "Starting Vulkan");
            return new VkInstance(out.get(0), info);
        }
    }

    private static VkPhysicalDevice best(VkInstance instance) throws Unable {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer n = stack.callocInt(1);
            Answer.check(VK10.vkEnumeratePhysicalDevices(instance, n, null), "Looking for graphics cards");
            if (n.get(0) == 0) throw new Unable("there's no graphics card for Vulkan");
            PointerBuffer all = stack.mallocPointer(n.get(0));
            Answer.check(VK10.vkEnumeratePhysicalDevices(instance, n, all), "Looking for graphics cards");
            VkPhysicalDevice best = null;
            int points = -1;
            List<String> not = new ArrayList<>();
            for (int i = 0; i < n.get(0); i++) {
                VkPhysicalDevice card = new VkPhysicalDevice(all.get(i), instance);
                VkPhysicalDeviceProperties p = VkPhysicalDeviceProperties.calloc(stack);
                VK10.vkGetPhysicalDeviceProperties(card, p);
                String missing = missing(card, p);
                if (missing != null) {
                    not.add(p.deviceNameString() + " " + missing);
                    continue;
                }
                int has = switch (p.deviceType()) {
                    case VK10.VK_PHYSICAL_DEVICE_TYPE_DISCRETE_GPU -> 3;
                    case VK10.VK_PHYSICAL_DEVICE_TYPE_INTEGRATED_GPU -> 2;
                    case VK10.VK_PHYSICAL_DEVICE_TYPE_VIRTUAL_GPU -> 1;
                    default -> 0;
                };
                // the first of the same kind, that's the one the system puts first
                if (has > points) {
                    best = card;
                    points = has;
                }
            }
            if (best == null) throw new Unable(String.join(", ", not));
            return best;
        }
    }

    private static String missing(VkPhysicalDevice card, VkPhysicalDeviceProperties p) {
        if (p.apiVersion() < VK11.VK_API_VERSION_1_1) return "only has the first version of Vulkan";
        if (!extensions(card).contains(KHRSwapchain.VK_KHR_SWAPCHAIN_EXTENSION_NAME)) return "can't show anything";
        if (family(card) < 0) return "can't draw to a window";
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkFormatProperties f = VkFormatProperties.calloc(stack);
            VK10.vkGetPhysicalDeviceFormatProperties(card, VK10.VK_FORMAT_D32_SFLOAT, f);
            int depth = VK10.VK_FORMAT_FEATURE_DEPTH_STENCIL_ATTACHMENT_BIT | VK10.VK_FORMAT_FEATURE_SAMPLED_IMAGE_BIT;
            if ((f.optimalTilingFeatures() & depth) != depth) return "can't keep how far away things are";
        }
        return null;
    }

    private static int family(VkPhysicalDevice card) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer n = stack.callocInt(1);
            VK10.vkGetPhysicalDeviceQueueFamilyProperties(card, n, null);
            VkQueueFamilyProperties.Buffer all = VkQueueFamilyProperties.calloc(n.get(0), stack);
            VK10.vkGetPhysicalDeviceQueueFamilyProperties(card, n, all);
            for (int i = 0; i < n.get(0); i++)
                if ((all.get(i).queueFlags() & VK10.VK_QUEUE_GRAPHICS_BIT) != 0 && GLFWVulkan.glfwGetPhysicalDevicePresentationSupport(card.getInstance(), card, i)) return i;
            return -1;
        }
    }

    private static Set<String> extensions(VkPhysicalDevice card) {
        Set<String> out = new HashSet<>();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer n = stack.callocInt(1);
            Answer.check(VK10.vkEnumerateDeviceExtensionProperties(card, (String) null, n, null), "What the card can do");
            VkExtensionProperties.Buffer all = VkExtensionProperties.calloc(n.get(0));
            try {
                Answer.check(VK10.vkEnumerateDeviceExtensionProperties(card, (String) null, n, all), "What the card can do");
                for (int i = 0; i < n.get(0); i++) out.add(all.get(i).extensionNameString());
            } finally {
                all.free();
            }
        }
        return out;
    }

    private Card(VkInstance instance, VkPhysicalDevice physical) {
        this.instance = instance;
        this.physical = physical;
        family = family(physical);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            Set<String> can = extensions(physical), use = new HashSet<>();
            use.add(KHRSwapchain.VK_KHR_SWAPCHAIN_EXTENSION_NAME);

            VkPhysicalDeviceFeatures2 has = VkPhysicalDeviceFeatures2.calloc(stack).sType$Default();
            VkPhysicalDeviceSynchronization2Features syncs = VkPhysicalDeviceSynchronization2Features.calloc(stack).sType$Default();
            VkPhysicalDeviceMultiDrawFeaturesEXT draws = VkPhysicalDeviceMultiDrawFeaturesEXT.calloc(stack).sType$Default();
            VkPhysicalDevicePortabilitySubsetFeaturesKHR part = VkPhysicalDevicePortabilitySubsetFeaturesKHR.calloc(stack).sType$Default();
            boolean subset = can.contains(KHRPortabilitySubset.VK_KHR_PORTABILITY_SUBSET_EXTENSION_NAME);
            if (can.contains(KHRSynchronization2.VK_KHR_SYNCHRONIZATION_2_EXTENSION_NAME)) has.pNext(syncs);
            if (can.contains(EXTMultiDraw.VK_EXT_MULTI_DRAW_EXTENSION_NAME)) has.pNext(draws);
            if (subset) has.pNext(part);
            VkPhysicalDeviceTimelineSemaphoreFeatures counts = VkPhysicalDeviceTimelineSemaphoreFeatures.calloc(stack).sType$Default();
            boolean counters = can.contains(KHRTimelineSemaphore.VK_KHR_TIMELINE_SEMAPHORE_EXTENSION_NAME);
            if (counters) has.pNext(counts);
            VK11.vkGetPhysicalDeviceFeatures2(physical, has);
            sync2 = syncs.synchronization2();
            manyDraws = draws.multiDraw();
            fans = !subset || part.triangleFans();
            VkPhysicalDeviceFeatures f = has.features();
            wireframe = f.fillModeNonSolid();
            logic = f.logicOp();
            bigPoints = f.largePoints();

            VkPhysicalDeviceProperties2 props = VkPhysicalDeviceProperties2.calloc(stack).sType$Default();
            VkPhysicalDeviceMultiDrawPropertiesEXT many = VkPhysicalDeviceMultiDrawPropertiesEXT.calloc(stack).sType$Default();
            if (manyDraws) props.pNext(many);
            VK11.vkGetPhysicalDeviceProperties2(physical, props);
            VkPhysicalDeviceProperties p = props.properties();
            VkPhysicalDeviceLimits l = p.limits();
            maxDraws = Math.max(1, many.maxMultiDrawCount());
            maxTexture = l.maxImageDimension2D();
            uniformStep = (int) Math.max(l.minUniformBufferOffsetAlignment(), 4);
            texelStep = (int) Math.max(l.minTexelBufferOffsetAlignment(), 1);
            copyStep = (int) Math.max(l.optimalBufferCopyOffsetAlignment(), 16);
            uniformRange = l.maxUniformBufferRange() < 0 ? Integer.MAX_VALUE : l.maxUniformBufferRange();
            movingUniforms = l.maxDescriptorSetUniformBuffersDynamic();
            anisotropy = f.samplerAnisotropy() ? l.maxSamplerAnisotropy() : 1;
            tick = l.timestampPeriod();
            timer = l.timestampComputeAndGraphics();
            name = p.deviceNameString();
            integrated = p.deviceType() != VK10.VK_PHYSICAL_DEVICE_TYPE_DISCRETE_GPU;
            vendor = vendor(p.vendorID());
            int api = p.apiVersion(), d = p.driverVersion();
            version = VK10.VK_VERSION_MAJOR(api) + "." + VK10.VK_VERSION_MINOR(api) + "." + VK10.VK_VERSION_PATCH(api);
            // NVIDIA counts in its own way
            driver = p.vendorID() == 0x10DE ? (d >>> 22) + "." + (d >>> 14 & 255) : VK10.VK_VERSION_MAJOR(d) + "." + VK10.VK_VERSION_MINOR(d) + "." + VK10.VK_VERSION_PATCH(d);

            VkPhysicalDeviceFeatures2 on = VkPhysicalDeviceFeatures2.calloc(stack).sType$Default();
            on.features().samplerAnisotropy(f.samplerAnisotropy()).fillModeNonSolid(wireframe).logicOp(logic).largePoints(bigPoints).depthClamp(f.depthClamp());
            VkDeviceCreateInfo info = VkDeviceCreateInfo.calloc(stack).sType$Default().pNext(on);
            if (sync2) {
                use.add(KHRSynchronization2.VK_KHR_SYNCHRONIZATION_2_EXTENSION_NAME);
                on.pNext(VkPhysicalDeviceSynchronization2Features.calloc(stack).sType$Default().synchronization2(true));
            }
            if (manyDraws) {
                use.add(EXTMultiDraw.VK_EXT_MULTI_DRAW_EXTENSION_NAME);
                on.pNext(VkPhysicalDeviceMultiDrawFeaturesEXT.calloc(stack).sType$Default().multiDraw(true));
            }
            if (counters && counts.timelineSemaphore()) {
                use.add(KHRTimelineSemaphore.VK_KHR_TIMELINE_SEMAPHORE_EXTENSION_NAME);
                on.pNext(VkPhysicalDeviceTimelineSemaphoreFeatures.calloc(stack).sType$Default().timelineSemaphore(true));
            }
            if (subset) {
                use.add(KHRPortabilitySubset.VK_KHR_PORTABILITY_SUBSET_EXTENSION_NAME);
                part.pNext(0);
                on.pNext(part);
            }
            PointerBuffer names = stack.mallocPointer(use.size());
            for (String e : use) names.put(stack.ASCII(e));
            info.ppEnabledExtensionNames(names.flip());
            info.pQueueCreateInfos(VkDeviceQueueCreateInfo.calloc(1, stack).sType$Default().queueFamilyIndex(family).pQueuePriorities(stack.floats(1)));
            VulkanSetup.device(physical, info, stack);
            PointerBuffer out = stack.mallocPointer(1);
            int answer = VK10.vkCreateDevice(physical, info, null, out);
            if (answer < 0 && VulkanSetup.undo(info)) answer = VK10.vkCreateDevice(physical, info, null, out);
            Answer.check(answer, "Opening " + name);
            device = new VkDevice(out.get(0), physical, info);
            PointerBuffer used = info.ppEnabledExtensionNames();
            for (int i = 0; used != null && i < used.remaining(); i++) use.add(MemoryUtil.memASCII(used.get(used.position() + i)));
            extensions = Set.copyOf(use);

            VK10.vkGetDeviceQueue(device, family, 0, out);
            queue = new VkQueue(out.get(0), device);
            VmaVulkanFunctions calls = VmaVulkanFunctions.calloc(stack).set(instance, device);
            VmaAllocatorCreateInfo pool = VmaAllocatorCreateInfo.calloc(stack).instance(instance).physicalDevice(physical).device(device)
                    .pVulkanFunctions(calls).vulkanApiVersion(VK11.VK_API_VERSION_1_1);
            Answer.check(Vma.vmaCreateAllocator(pool, out), "Graphics memory");
            memory = out.get(0);
        }
        Vantix.LOG.info("Vulkan {} on {} (driver {})", version, name, driver);
    }

    private static String vendor(int id) {
        return switch (id) {
            case 0x10DE -> "NVIDIA";
            case 0x1002 -> "AMD";
            case 0x8086 -> "Intel";
            case 0x106B -> "Apple";
            case 0x10005 -> "Mesa";
            case 0x5143 -> "Qualcomm";
            default -> "0x" + Integer.toHexString(id);
        };
    }

    /** Whether the card can show this window. */
    boolean shows(long surface) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer yes = stack.callocInt(1);
            return KHRSurface.vkGetPhysicalDeviceSurfaceSupportKHR(physical, family, surface, yes) >= 0 && yes.get(0) != 0;
        }
    }

    long surface(long window) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer out = stack.mallocLong(1);
            Answer.check(GLFWVulkan.glfwCreateWindowSurface(instance, window, null, out), "The window");
            return out.get(0);
        }
    }

    @Override public void close() {
        Vma.vmaDestroyAllocator(memory);
        VK10.vkDestroyDevice(device, null);
        VK10.vkDestroyInstance(instance, null);
    }
}
