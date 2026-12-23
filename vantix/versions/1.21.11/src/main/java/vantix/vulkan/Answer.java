package vantix.vulkan;

import org.lwjgl.vulkan.VK10;

/** What a call to Vulkan answers. */
final class Answer {
    private Answer() {}

    static final int LOST = VK10.VK_ERROR_DEVICE_LOST;

    static final class Failed extends RuntimeException {
        final int code;

        Failed(int code, String what) {
            super(what + ": " + name(code));
            this.code = code;
        }
    }

    static void check(int answer, String what) {
        if (answer < 0) throw new Failed(answer, what);
    }

    static String name(int code) {
        return switch (code) {
            case VK10.VK_ERROR_OUT_OF_HOST_MEMORY -> "out of memory";
            case VK10.VK_ERROR_OUT_OF_DEVICE_MEMORY -> "out of graphics memory";
            case VK10.VK_ERROR_INITIALIZATION_FAILED -> "couldn't be started";
            case VK10.VK_ERROR_DEVICE_LOST -> "the graphics card stopped answering";
            case VK10.VK_ERROR_LAYER_NOT_PRESENT -> "a layer is missing";
            case VK10.VK_ERROR_EXTENSION_NOT_PRESENT -> "an extension is missing";
            case VK10.VK_ERROR_FEATURE_NOT_PRESENT -> "a feature is missing";
            case VK10.VK_ERROR_INCOMPATIBLE_DRIVER -> "the driver doesn't have Vulkan";
            default -> "error " + code;
        };
    }
}
