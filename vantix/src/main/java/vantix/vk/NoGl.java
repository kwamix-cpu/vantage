package vantix.vk;

import com.mojang.blaze3d.platform.Window;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;
import org.lwjgl.BufferUtils;
import org.lwjgl.PointerBuffer;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.opengl.GLCapabilities;
import org.lwjgl.system.FunctionProvider;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.VkAllocationFunction;
import org.lwjgl.vulkan.VkAllocationFunctionI;
import org.spongepowered.asm.mixin.transformer.meta.MixinMerged;
import vantix.Vantix;
import vantix.compat.Mc;

import java.lang.reflect.Field;
import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.function.ToLongFunction;

/**
 * Some mods call OpenGL themselves, which ends the whole program when there is none. With Vulkan each of its functions
 * is one of ours: a few questions get an answer, everything else does nothing. Which mod it was is noted in the log,
 * and the player is told when something of it may be missing on the screen.
 */
public final class NoGl {
    private NoGl() {}

    /** What the game sets up for itself with either anyway. Nothing is missing without these. */
    private static final Set<String> HARMLESS = Set.of("glEnable", "glDisable", "glBlendFunc", "glBlendFuncSeparate", "glBlendEquation", "glDepthFunc", "glDepthMask", "glColorMask",
            "glCullFace", "glPolygonMode", "glPolygonOffset", "glLineWidth", "glScissor", "glViewport", "glFinish", "glFlush", "glGetError", "glPixelStorei");
    private static final Set<String> THERE = Set.of("GL_ARB_sampler_objects", "GL_ARB_framebuffer_object", "GL_ARB_map_buffer_range", "GL_ARB_vertex_array_object", "GL_ARB_sync",
            "GL_ARB_uniform_buffer_object", "GL_ARB_copy_buffer", "GL_ARB_instanced_arrays", "GL_ARB_draw_elements_base_vertex", "GL_ARB_texture_storage", "GL_EXT_framebuffer_object",
            "GL_ARB_vertex_buffer_object", "GL_ARB_shader_objects", "GL_ARB_vertex_shader", "GL_ARB_fragment_shader", "GL_ARB_multitexture", "GL_ARB_pixel_buffer_object");
    private static final StackWalker STACK = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    /** Looking who called takes a while, so after the first ones only some are looked at. Not a round number, or it might always hit the same one of a frame. */
    private static final int FIRST = 256, SOME = 1021;

    private static String vendor, card, driver;
    private static int widest;
    private static long calls;
    private static final long[] texts = new long[3];
    // only used by the thread that draws, no other has these functions
    private static final Set<String> noted = new HashSet<>(), told = new HashSet<>();
    private static final List<String> tell = new ArrayList<>();

    /** Puts them in place for this thread. */
    public static void start(String vendor, String card, String driver, int widest) { start(vendor, card, driver, widest, null); }

    /** Those there's a real one for are asked for first, by name. The answer is where it is, or 0. */
    public static void start(String vendor, String card, String driver, int widest, @Nullable ToLongFunction<String> real) {
        NoGl.vendor = vendor;
        NoGl.card = card;
        NoGl.driver = driver;
        NoGl.widest = widest;
        try {
            long nothing = function((a, b, c, d) -> {
                called(false);
                return 0;
            }), text = function((what, b, c, d) -> {
                long out = text((int) what);
                called(out != 0);
                return out;
            }), number = function((what, to, c, d) -> {
                called(number((int) what, to));
                return 0;
            }), fence = function((a, b, c, d) -> {
                // whoever waits with these wants the card not to be far behind, and it never is
                called(true);
                return GL32C.GL_ALREADY_SIGNALED;
            });
            FunctionProvider all = bytes -> {
                String name = MemoryUtil.memASCII(MemoryUtil.memAddress(bytes));
                long own = real == null ? 0 : real.applyAsLong(name);
                return own != 0 ? own : switch (name) {
                    case "glGetString" -> text;
                    case "glGetIntegerv" -> number;
                    case "glFenceSync", "glClientWaitSync", "glDeleteSync" -> fence;
                    default -> nothing;
                };
            };
            var make = GLCapabilities.class.getDeclaredConstructor(FunctionProvider.class, Set.class, boolean.class, IntFunction.class);
            make.setAccessible(true);
            GLCapabilities can = make.newInstance(all, new Everything(), false, (IntFunction<PointerBuffer>) BufferUtils::createPointerBuffer);
            if (real != null) honest(can);
            GL.setCapabilities(can);
            ClientTickEvents.END_CLIENT_TICK.register(NoGl::tick);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            Vantix.LOG.warn("Mods that call OpenGL themselves will crash the game with Vulkan", e);
        }
    }

    /** What came after OpenGL 3.3 isn't really there, and mods that look have another way. The functions stay, for those that don't. */
    private static void honest(GLCapabilities can) throws ReflectiveOperationException {
        for (Field f : GLCapabilities.class.getFields()) {
            if (f.getType() != boolean.class) continue;
            String name = f.getName();
            boolean there = name.startsWith("OpenGL") ? name.compareTo("OpenGL33") <= 0 : THERE.contains(name);
            if (there) continue;
            f.setAccessible(true);
            f.setBoolean(can, false);
        }
    }

    /**
     * A function that native code can call. Any kind that takes and returns numbers as big as an address will do: the
     * first two are those of the function it stands in for, and what's after them is never looked at.
     */
    private static long function(VkAllocationFunctionI does) { return VkAllocationFunction.create(does).address(); }

    /** All extensions there are, as only the functions of those are asked for. */
    private static final class Everything extends AbstractSet<String> {
        @Override public boolean contains(Object o) { return true; }

        @Override public Iterator<String> iterator() { return Collections.emptyIterator(); }

        @Override public int size() { return 0; }
    }

    private static long text(int what) {
        int i = switch (what) {
            case GL11C.GL_VENDOR -> 0;
            case GL11C.GL_RENDERER -> 1;
            case GL11C.GL_VERSION -> 2;
            default -> -1;
        };
        if (i < 0) return 0;
        // kept for good, like a driver does
        if (texts[i] == 0) texts[i] = MemoryUtil.memAddress(MemoryUtil.memUTF8(i == 0 ? vendor : i == 1 ? card : driver));
        return texts[i];
    }

    private static boolean number(int what, long to) {
        if (what == GL11C.GL_VIEWPORT || what == GL11C.GL_SCISSOR_BOX) {
            Window window = Minecraft.getInstance().getWindow();
            MemoryUtil.memPutInt(to, 0);
            MemoryUtil.memPutInt(to + 4, 0);
            MemoryUtil.memPutInt(to + 8, window.getWidth());
            MemoryUtil.memPutInt(to + 12, window.getHeight());
            return true;
        }
        // whoever asks reads what's there, so something has to be
        MemoryUtil.memPutInt(to, what == GL11C.GL_MAX_TEXTURE_SIZE ? widest : 0);
        return what == GL11C.GL_MAX_TEXTURE_SIZE;
    }

    private static void called(boolean answered) {
        if (calls++ >= FIRST && calls % SOME != 0) return;
        try {
            List<StackWalker.StackFrame> frames = STACK.walk(all -> all.dropWhile(f -> !f.getClassName().startsWith("org.lwjgl.opengl.")).limit(16).toList());
            for (var f : frames) {
                // the game's own way to OpenGL can be used by mods as well
                if (f.getClassName().startsWith("org.lwjgl.") || f.getClassName().startsWith("com.mojang.blaze3d.opengl.")) continue;
                String what = frames.get(0).getMethodName();
                if (what.startsWith("ngl")) what = what.substring(1);
                if (!noted.add(what + f.getClassName())) return;
                String who = who(f);
                boolean fine = answered || HARMLESS.contains(what);
                Vantix.LOG.warn("{} called {} itself in {}.{}. With Vulkan {}", who == null ? "Something" : who, what, f.getClassName(), f.getMethodName(),
                        fine ? "that's taken care of" : "it does nothing, so something of it may be missing");
                if (!fine && told.add(who == null ? "A mod" : who)) tell.add(who == null ? "A mod" : who);
                return;
            }
        } catch (RuntimeException | LinkageError e) {
            // it mustn't get out into native code
            Vantix.LOG.debug("Couldn't tell which mod called OpenGL", e);
        }
    }

    /** The name of the mod that code is from. */
    private static @Nullable String who(StackWalker.StackFrame f) {
        String name = f.getClassName();
        try {
            // code of a mixin is in the class it was put into
            var from = f.getDeclaringClass().getDeclaredMethod(f.getMethodName(), f.getMethodType().parameterArray()).getAnnotation(MixinMerged.class);
            if (from != null) name = from.mixin();
        } catch (ReflectiveOperationException | LinkageError ignored) {
            // not one of those
        }
        String file = name.replace('.', '/') + ".class";
        for (ModContainer mod : FabricLoader.getInstance().getAllMods())
            if (!mod.getMetadata().getId().equals("java") && mod.findPath(file).isPresent()) return mod.getMetadata().getName();
        return null;
    }

    private static void tick(Minecraft mc) {
        if (tell.isEmpty() || Mc.loading()) return;
        for (String who : tell) Mc.tell(who + " needs OpenGL", "Something of it may be missing with Vulkan.");
        tell.clear();
    }
}
