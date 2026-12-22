package vantix.input;

import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.Platform;
import org.lwjgl.system.Pointer;
import org.lwjgl.system.windows.User32;
import vantix.Vantix;

/**
 * Reads all mouse movements that Windows has waiting in one go. A fast mouse moves up to 8000 times a second, and
 * otherwise each of those goes through the window's code, into Java and through the game, one at a time, before a frame can go
 * on. It's read right before the game looks for input, so nothing arrives later than it did.
 */
public final class RawMouse {
    private RawMouse() {}

    /** Takes how far the mouse moved. */
    public interface Mover {
        void vantix$move(double x, double y);
    }

    // Windows' RAWINPUT: a header of 24 bytes, and then what the device sent
    private static final int HEADER = 24, KIND = 0, SIZE = 4, FLAGS = 24, X = 36, Y = 40, MOUSE = 0, ABSOLUTE = 1, ALL_SCREENS = 2;
    private static final int BUFFER = 64 * 1024;

    private static long read, buffer, size;
    private static boolean ready, off;

    // some devices, like the ones of remote desktops, only say where they are and not how far they moved
    private static boolean placed;
    private static double lastX, lastY;

    private static boolean start() {
        ready = true;
        // the layout above is the 64-bit one
        if (Platform.get() != Platform.WINDOWS || !Pointer.BITS64) {
            off = true;
            return false;
        }
        try {
            read = User32.getLibrary().getFunctionAddress("GetRawInputBuffer");
        } catch (Throwable t) {
            Vantix.LOG.info("Mouse movements are read one by one: {}", t.toString());
        }
        off = read == 0;
        if (off) return false;
        buffer = MemoryUtil.nmemAlignedAllocChecked(8, BUFFER);
        size = MemoryUtil.nmemAllocChecked(4);
        return true;
    }

    /** A new grab of the mouse: where it was before doesn't count. */
    public static void grabbed() {
        placed = false;
    }

    /** On the thread that has the window, right before it handles what's waiting. */
    public static void read(Mover mover) {
        if (off || !ready && !start()) return;
        double x = 0, y = 0;
        while (true) {
            MemoryUtil.memPutInt(size, BUFFER);
            int count = JNI.callPPI(buffer, size, HEADER, read);
            if (count <= 0) {
                if (count < 0) {
                    // the window's own code still handles what's left
                    off = true;
                    Vantix.LOG.info("Mouse movements are read one by one: Windows doesn't give them all at once");
                }
                break;
            }
            long at = buffer;
            for (int i = 0; i < count; i++) {
                if (MemoryUtil.memGetInt(at + KIND) == MOUSE) {
                    int toX = MemoryUtil.memGetInt(at + X), toY = MemoryUtil.memGetInt(at + Y);
                    int flags = MemoryUtil.memGetShort(at + FLAGS);
                    if ((flags & ABSOLUTE) == 0) {
                        x += toX;
                        y += toY;
                    } else {
                        // 0 to 65535 across the screen
                        boolean all = (flags & ALL_SCREENS) != 0;
                        double nowX = toX / 65535.0 * User32.GetSystemMetrics(all ? User32.SM_CXVIRTUALSCREEN : User32.SM_CXSCREEN);
                        double nowY = toY / 65535.0 * User32.GetSystemMetrics(all ? User32.SM_CYVIRTUALSCREEN : User32.SM_CYSCREEN);
                        if (placed) {
                            x += nowX - lastX;
                            y += nowY - lastY;
                        }
                        placed = true;
                        lastX = nowX;
                        lastY = nowY;
                    }
                }
                at += MemoryUtil.memGetInt(at + SIZE) + 7 & ~7L;
            }
        }
        if (x != 0 || y != 0) mover.vantix$move(x, y);
    }
}
