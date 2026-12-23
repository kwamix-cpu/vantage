package vantix.vulkan;

import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL12C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.VK10;

/**
 * How the pixels of a picture are written down: which color each part of one is, and what kind of number.
 * OpenGL turns any kind into any other on the way to the card and back, Vulkan never does.
 */
record Pixels(int[] colors, int type, int bytes) {
    /** How the card keeps them, in Vulkan's number, and the same as it would be said with OpenGL. */
    record Kept(int kind, Pixels as) {}

    private static final int[] R = {0}, RG = {0, 1}, RGB = {0, 1, 2}, BGR = {2, 1, 0}, RGBA = {0, 1, 2, 3}, BGRA = {2, 1, 0, 3}, A = {3};

    /** What a mod calls it, or null when it's something nobody uses. */
    static @Nullable Pixels of(int format, int type) {
        int[] colors = switch (format) {
            case GL11C.GL_RED, GL30C.GL_RED_INTEGER, GL11C.GL_DEPTH_COMPONENT, 0x1909 /* luminance */ -> R;
            case GL30C.GL_RG, GL30C.GL_RG_INTEGER -> RG;
            case GL11C.GL_RGB, GL30C.GL_RGB_INTEGER -> RGB;
            case GL12C.GL_BGR -> BGR;
            case GL11C.GL_RGBA, GL30C.GL_RGBA_INTEGER -> RGBA;
            case GL12C.GL_BGRA -> BGRA;
            case GL11C.GL_ALPHA -> A;
            default -> null;
        };
        if (colors == null) return null;
        int bytes = switch (type) {
            case GL11C.GL_UNSIGNED_BYTE, GL11C.GL_BYTE -> colors.length;
            case GL11C.GL_UNSIGNED_SHORT, GL11C.GL_SHORT, GL30C.GL_HALF_FLOAT -> colors.length * 2;
            case GL11C.GL_FLOAT, GL11C.GL_INT, GL11C.GL_UNSIGNED_INT -> colors.length * 4;
            case GL12C.GL_UNSIGNED_INT_8_8_8_8, GL12C.GL_UNSIGNED_INT_8_8_8_8_REV -> 4;
            default -> 0;
        };
        return bytes == 0 ? null : new Pixels(colors, type, bytes);
    }

    /** How a picture of this kind is kept, or null when there's none like that. */
    static @Nullable Kept kept(int inside) {
        return switch (inside) {
            case GL11C.GL_RGBA, GL11C.GL_RGBA8, GL11C.GL_RGB, GL11C.GL_RGB8, GL30C.GL_SRGB8_ALPHA8, 0x8C41 /* srgb8 */, 4, 3, GL12C.GL_BGRA, 0x8056 /* rgba4 */, 0x8057 /* rgb5a1 */, 0x8D62 /* rgb565 */ ->
                    kept(VK10.VK_FORMAT_R8G8B8A8_UNORM, GL11C.GL_RGBA, GL11C.GL_UNSIGNED_BYTE);
            case GL11C.GL_RED, GL30C.GL_R8, 1, 0x1909, 0x8040 -> kept(VK10.VK_FORMAT_R8_UNORM, GL11C.GL_RED, GL11C.GL_UNSIGNED_BYTE);
            case GL30C.GL_RG, GL30C.GL_RG8 -> kept(VK10.VK_FORMAT_R8G8_UNORM, GL30C.GL_RG, GL11C.GL_UNSIGNED_BYTE);
            case GL30C.GL_RGBA16F, GL30C.GL_RGB16F, GL30C.GL_R11F_G11F_B10F -> kept(VK10.VK_FORMAT_R16G16B16A16_SFLOAT, GL11C.GL_RGBA, GL30C.GL_HALF_FLOAT);
            case GL11C.GL_RGBA16, GL11C.GL_RGB10_A2 -> kept(VK10.VK_FORMAT_R16G16B16A16_UNORM, GL11C.GL_RGBA, GL11C.GL_UNSIGNED_SHORT);
            case GL30C.GL_RGBA32F, GL30C.GL_RGB32F -> kept(VK10.VK_FORMAT_R32G32B32A32_SFLOAT, GL11C.GL_RGBA, GL11C.GL_FLOAT);
            case GL30C.GL_RG16F -> kept(VK10.VK_FORMAT_R16G16_SFLOAT, GL30C.GL_RG, GL30C.GL_HALF_FLOAT);
            case GL30C.GL_RG32F -> kept(VK10.VK_FORMAT_R32G32_SFLOAT, GL30C.GL_RG, GL11C.GL_FLOAT);
            case GL30C.GL_R16F -> kept(VK10.VK_FORMAT_R16_SFLOAT, GL11C.GL_RED, GL30C.GL_HALF_FLOAT);
            case GL30C.GL_R32F -> kept(VK10.VK_FORMAT_R32_SFLOAT, GL11C.GL_RED, GL11C.GL_FLOAT);
            case GL30C.GL_R8I -> kept(VK10.VK_FORMAT_R8_SINT, GL30C.GL_RED_INTEGER, GL11C.GL_BYTE);
            case GL30C.GL_R8UI -> kept(VK10.VK_FORMAT_R8_UINT, GL30C.GL_RED_INTEGER, GL11C.GL_UNSIGNED_BYTE);
            case GL30C.GL_R32I -> kept(VK10.VK_FORMAT_R32_SINT, GL30C.GL_RED_INTEGER, GL11C.GL_INT);
            case GL30C.GL_R32UI -> kept(VK10.VK_FORMAT_R32_UINT, GL30C.GL_RED_INTEGER, GL11C.GL_UNSIGNED_INT);
            case GL30C.GL_RGBA32I -> kept(VK10.VK_FORMAT_R32G32B32A32_SINT, GL30C.GL_RGBA_INTEGER, GL11C.GL_INT);
            case GL30C.GL_RGBA32UI -> kept(VK10.VK_FORMAT_R32G32B32A32_UINT, GL30C.GL_RGBA_INTEGER, GL11C.GL_UNSIGNED_INT);
            case GL11C.GL_DEPTH_COMPONENT, 0x81A5, 0x81A6, 0x81A7, GL30C.GL_DEPTH_COMPONENT32F, GL30C.GL_DEPTH24_STENCIL8, GL30C.GL_DEPTH32F_STENCIL8, GL30C.GL_DEPTH_STENCIL ->
                    kept(VK10.VK_FORMAT_D32_SFLOAT, GL11C.GL_DEPTH_COMPONENT, GL11C.GL_FLOAT);
            default -> null;
        };
    }

    private static Kept kept(int kind, int format, int type) { return new Kept(kind, of(format, type)); }

    /** The one the card uses for a texture of the game. */
    static Pixels game(int kind) {
        return switch (kind) {
            case VK10.VK_FORMAT_R8_UNORM -> of(GL11C.GL_RED, GL11C.GL_UNSIGNED_BYTE);
            case VK10.VK_FORMAT_R8_SINT -> of(GL30C.GL_RED_INTEGER, GL11C.GL_BYTE);
            case VK10.VK_FORMAT_D32_SFLOAT -> of(GL11C.GL_DEPTH_COMPONENT, GL11C.GL_FLOAT);
            default -> of(GL11C.GL_RGBA, GL11C.GL_UNSIGNED_BYTE);
        };
    }

    /** One byte for each color, and all four of them. */
    private boolean small() { return bytes == 4 && colors.length == 4; }

    /** Where in a pixel this color is. */
    private int place(int color) {
        int i = 0;
        while (colors[i] != color) i++;
        return type == GL12C.GL_UNSIGNED_INT_8_8_8_8 ? 3 - i : i;
    }

    boolean same(Pixels o) {
        if (bytes != o.bytes || colors.length != o.colors.length) return false;
        if (small() && o.small()) {
            for (int c = 0; c < 4; c++) if (place(c) != o.place(c)) return false;
            return true;
        }
        return type == o.type && java.util.Arrays.equals(colors, o.colors);
    }

    /** Writes all of these down in another way. */
    static void turn(long from, long line, Pixels a, long to, long lineTo, Pixels b, int width, int height) {
        if (a.same(b)) {
            if (line == lineTo && line == (long) width * a.bytes) MemoryUtil.memCopy(from, to, line * height);
            else for (int y = 0; y < height; y++) MemoryUtil.memCopy(from + y * line, to + y * lineTo, (long) width * a.bytes);
            return;
        }
        if (a.small() && b.small()) {
            int r = a.place(0) * 8, g = a.place(1) * 8, l = a.place(2) * 8, o = a.place(3) * 8, r2 = b.place(0) * 8, g2 = b.place(1) * 8, l2 = b.place(2) * 8, o2 = b.place(3) * 8;
            for (int y = 0; y < height; y++) for (long at = from + y * line, end = at + width * 4L, out = to + y * lineTo; at < end; at += 4, out += 4) {
                int p = MemoryUtil.memGetInt(at);
                MemoryUtil.memPutInt(out, (p >>> r & 255) << r2 | (p >>> g & 255) << g2 | (p >>> l & 255) << l2 | (p >>> o & 255) << o2);
            }
            return;
        }
        float[] pixel = new float[4];
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            pixel[0] = pixel[1] = pixel[2] = 0;
            pixel[3] = 1;
            a.get(from + y * line + (long) x * a.bytes, pixel);
            b.put(to + y * lineTo + (long) x * b.bytes, pixel);
        }
    }

    private void get(long at, float[] to) {
        for (int i = 0; i < colors.length; i++)
            to[colors[i]] = switch (type) {
                case GL11C.GL_UNSIGNED_BYTE, GL12C.GL_UNSIGNED_INT_8_8_8_8_REV -> (MemoryUtil.memGetByte(at + i) & 255) / 255F;
                case GL12C.GL_UNSIGNED_INT_8_8_8_8 -> (MemoryUtil.memGetByte(at + 3 - i) & 255) / 255F;
                case GL11C.GL_BYTE -> MemoryUtil.memGetByte(at + i);
                case GL11C.GL_UNSIGNED_SHORT -> (MemoryUtil.memGetShort(at + i * 2L) & 65535) / 65535F;
                case GL11C.GL_SHORT -> MemoryUtil.memGetShort(at + i * 2L) / 32767F;
                case GL30C.GL_HALF_FLOAT -> Float.float16ToFloat(MemoryUtil.memGetShort(at + i * 2L));
                case GL11C.GL_FLOAT -> MemoryUtil.memGetFloat(at + i * 4L);
                default -> MemoryUtil.memGetInt(at + i * 4L);
            };
    }

    private void put(long at, float[] from) {
        for (int i = 0; i < colors.length; i++) {
            float v = from[colors[i]];
            switch (type) {
                case GL11C.GL_UNSIGNED_BYTE, GL12C.GL_UNSIGNED_INT_8_8_8_8_REV -> MemoryUtil.memPutByte(at + i, (byte) Math.round(Math.clamp(v, 0F, 1F) * 255));
                case GL12C.GL_UNSIGNED_INT_8_8_8_8 -> MemoryUtil.memPutByte(at + 3 - i, (byte) Math.round(Math.clamp(v, 0F, 1F) * 255));
                case GL11C.GL_BYTE -> MemoryUtil.memPutByte(at + i, (byte) v);
                case GL11C.GL_UNSIGNED_SHORT -> MemoryUtil.memPutShort(at + i * 2L, (short) Math.round(Math.clamp(v, 0F, 1F) * 65535));
                case GL11C.GL_SHORT -> MemoryUtil.memPutShort(at + i * 2L, (short) Math.round(Math.clamp(v, -1F, 1F) * 32767));
                case GL30C.GL_HALF_FLOAT -> MemoryUtil.memPutShort(at + i * 2L, Float.floatToFloat16(v));
                case GL11C.GL_FLOAT -> MemoryUtil.memPutFloat(at + i * 4L, v);
                default -> MemoryUtil.memPutInt(at + i * 4L, (int) v);
            }
        }
    }
}
