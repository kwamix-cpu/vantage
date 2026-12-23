package vantix.vk;

import org.joml.Vector4f;
import org.lwjgl.vulkan.VK10;

/** What {@link Passes} knows of a texture. */
public final class Look {
    /** Has it. */
    public interface Of { Look vantix$look(); }

    /** The way it's laid out on the card. The game leaves everything in the general one. */
    int layout = VK10.VK_IMAGE_LAYOUT_GENERAL;
    /** It's drawn onto and looked at in one go, which only the general layout is for. */
    boolean mixed;
    /** It's to be cleared before anything else happens to it: a colour, or a depth. */
    boolean toClear;
    final Vector4f color = new Vector4f();
    double depth;
    /** The last run of drawing onto it. */
    long run;

    /** Nothing about it is different from how the game left it. */
    boolean plain() { return !toClear && layout == VK10.VK_IMAGE_LAYOUT_GENERAL; }
}
