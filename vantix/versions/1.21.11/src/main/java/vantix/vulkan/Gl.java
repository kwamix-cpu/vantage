package vantix.vulkan;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL13C;
import org.lwjgl.opengl.GL14C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL21C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL31C;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.system.APIUtil;
import org.lwjgl.system.CallbackI;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.libffi.FFICIF;
import org.lwjgl.system.libffi.FFIType;
import org.lwjgl.system.libffi.LibFFI;
import org.lwjgl.vulkan.VK10;
import vantix.Vantix;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * OpenGL 3.3 for mods that draw with it themselves, done with our Vulkan. They call its functions as always, and each
 * of those is one of these. Not all there is, but what mods for this version of the game use.
 */
final class Gl {
    static final int UNITS = 32;
    private static final int CORNERS = 16;
    private static int numbers;

    /** A number nothing else has. */
    static synchronized int number() { return ++numbers; }

    static void gone(Texture t) {
        Gpu gpu = Gpu.now();
        if (gpu != null) gpu.gl.images.gone(t);
    }

    static void gone(Buffer b) {
        Gpu gpu = Gpu.now();
        if (gpu != null) gpu.gl.memory.gone(b);
    }

    private final Gpu gpu;
    private final Commands commands;
    private final GlMemory memory;
    final GlImages images;
    private final GlShaders shaders;

    Gl(Gpu gpu, Commands commands) {
        this.gpu = gpu;
        this.commands = commands;
        memory = new GlMemory(this, gpu, commands);
        images = new GlImages(gpu, commands, memory);
        shaders = new GlShaders(gpu);
        arrays.put(0, way);
        about();
    }

    void add(Texture t) { images.add(t); }

    void add(Buffer b) { memory.add(b); }

    Texture real(GpuTexture t) { return images.real(t); }

    /** The game starts to draw something. What mods bound before isn't for that, and they have to say it again afterwards. */
    void passing() {
        if (!images.touched) return;
        images.touched = false;
        int was = images.unit;
        for (int i = 0; i < 12; i++) if (images.bound[i] != 0) {
            GlStateManager._activeTexture(GL13C.GL_TEXTURE0 + i);
            GlStateManager._bindTexture(0);
        }
        GlStateManager._activeTexture(GL13C.GL_TEXTURE0 + was);
        images.touched = false;
    }

    // the functions

    /** Does what one of the functions does. What it's given is a list of where each thing is. */
    private interface Does { long call(long all); }

    private record Function(String takes, Does does) {}

    private final Map<String, Function> functions = new HashMap<>();
    private final Map<String, FFICIF> kinds = new HashMap<>();
    private static final List<Object> KEPT = new ArrayList<>();
    private static boolean told;

    /** Where a function is, or 0 when there's none of this name. */
    long function(String name) {
        Function f = functions.get(name);
        for (String end : List.of("ARB", "EXT", "OES", "APPLE")) if (f == null && name.endsWith(end)) f = functions.get(name.substring(0, name.length() - end.length()));
        if (f == null) return 0;
        FFICIF kind = kinds.computeIfAbsent(f.takes, Gl::kind);
        char gives = f.takes.charAt(0);
        Does does = f.does;
        CallbackI out = new CallbackI() {
            @Override public FFICIF getCallInterface() { return kind; }

            @Override public void callback(long to, long all) {
                long answer = 0;
                try {
                    answer = does.call(all);
                } catch (RuntimeException | LinkageError | OutOfMemoryError e) {
                    // it can't go through what called this
                    if (!told) Vantix.LOG.warn("Couldn't do {} of a mod with Vulkan", name, e);
                    told = true;
                }
                if (gives == 'p') APIUtil.apiClosureRetP(to, answer);
                else if (gives == 'z') APIUtil.apiClosureRet(to, answer != 0);
                else if (gives == 'i') APIUtil.apiClosureRet(to, (int) answer);
            }
        };
        KEPT.add(out);
        return out.address();
    }

    private static FFICIF kind(String takes) {
        FFIType[] in = new FFIType[takes.length() - 1];
        for (int i = 0; i < in.length; i++) in[i] = type(takes.charAt(i + 1));
        return APIUtil.apiCreateCIF(LibFFI.FFI_DEFAULT_ABI, type(takes.charAt(0)), in);
    }

    private static FFIType type(char c) {
        return switch (c) {
            case 'v' -> LibFFI.ffi_type_void;
            case 'i' -> LibFFI.ffi_type_sint32;
            case 'z' -> LibFFI.ffi_type_uint8;
            case 'f' -> LibFFI.ffi_type_float;
            case 'd' -> LibFFI.ffi_type_double;
            case 'p' -> LibFFI.ffi_type_pointer;
            default -> throw new IllegalArgumentException(String.valueOf(c));
        };
    }

    private static int i(long all, int n) { return MemoryUtil.memGetInt(MemoryUtil.memGetAddress(all + (long) n * Long.BYTES)); }

    private static boolean z(long all, int n) { return MemoryUtil.memGetByte(MemoryUtil.memGetAddress(all + (long) n * Long.BYTES)) != 0; }

    private static float f(long all, int n) { return MemoryUtil.memGetFloat(MemoryUtil.memGetAddress(all + (long) n * Long.BYTES)); }

    private static double d(long all, int n) { return MemoryUtil.memGetDouble(MemoryUtil.memGetAddress(all + (long) n * Long.BYTES)); }

    private static long p(long all, int n) { return MemoryUtil.memGetAddress(MemoryUtil.memGetAddress(all + (long) n * Long.BYTES)); }

    private interface Runs { void call(long all); }

    private void does(String name, String takes, Runs what) {
        functions.put(name, new Function("v" + takes, a -> {
            what.call(a);
            return 0;
        }));
    }

    private void gives(String name, String takes, Does what) { functions.put(name, new Function(takes, what)); }

    private interface Makes { int one(); }

    private interface Takes { void one(int id); }

    /** Those that make and delete several. */
    private void many(String what, Makes make, Takes delete) {
        does("glGen" + what, "ip", a -> { for (int i = 0; i < i(a, 0); i++) MemoryUtil.memPutInt(p(a, 1) + i * 4L, make.one()); });
        does("glDelete" + what, "ip", a -> { for (int i = 0; i < i(a, 0); i++) delete.one(MemoryUtil.memGetInt(p(a, 1) + i * 4L)); });
    }

    private void about() {
        // pictures
        many("Textures", images::make, images::delete);
        many("Samplers", images::makeTaste, images::deleteTaste);
        does("glActiveTexture", "i", a -> images.unit = Math.clamp(i(a, 0) - GL13C.GL_TEXTURE0, 0, UNITS - 1));
        does("glBindTexture", "ii", a -> images.bind(i(a, 0), i(a, 1)));
        gives("glIsTexture", "zi", a -> images.image(i(a, 0)) == null ? 0 : 1);
        does("glBindSampler", "ii", a -> { if (i(a, 0) >= 0 && i(a, 0) < UNITS) images.looking[i(a, 0)] = i(a, 1); });
        does("glSamplerParameteri", "iii", a -> images.taste(i(a, 0), i(a, 1), i(a, 2)));
        does("glSamplerParameterf", "iif", a -> images.taste(i(a, 0), i(a, 1), f(a, 2)));
        does("glTexParameteri", "iii", a -> images.param(i(a, 0), i(a, 1), i(a, 2)));
        does("glTexParameterf", "iif", a -> images.param(i(a, 0), i(a, 1), f(a, 2)));
        does("glTexParameteriv", "iip", a -> images.param(i(a, 0), i(a, 1), MemoryUtil.memGetInt(p(a, 2))));
        does("glTexParameterfv", "iip", a -> images.param(i(a, 0), i(a, 1), MemoryUtil.memGetFloat(p(a, 2))));
        does("glGetTexParameteriv", "iip", a -> MemoryUtil.memPutInt(p(a, 2), images.param(i(a, 0), i(a, 1))));
        does("glGetTexParameterfv", "iip", a -> MemoryUtil.memPutFloat(p(a, 2), images.param(i(a, 0), i(a, 1))));
        does("glGetTexLevelParameteriv", "iiip", a -> MemoryUtil.memPutInt(p(a, 3), images.size(i(a, 0), i(a, 1), i(a, 2))));
        does("glPixelStorei", "ii", a -> images.store(i(a, 0), i(a, 1)));
        does("glPixelStoref", "if", a -> images.store(i(a, 0), (int) f(a, 1)));
        does("glTexImage2D", "iiiiiiiip", a -> {
            images.room(i(a, 0), i(a, 2), i(a, 1), i(a, 3), i(a, 4), 1);
            if (p(a, 8) != 0 || memory.unpack != 0) images.put(i(a, 0), i(a, 1), 0, 0, i(a, 3), i(a, 4), i(a, 6), i(a, 7), p(a, 8));
        });
        does("glTexStorage2D", "iiiii", a -> images.room(i(a, 0), i(a, 2), 0, i(a, 3), i(a, 4), i(a, 1)));
        does("glTexSubImage2D", "iiiiiiiip", a -> images.put(i(a, 0), i(a, 1), i(a, 2), i(a, 3), i(a, 4), i(a, 5), i(a, 6), i(a, 7), p(a, 8)));
        does("glGetTexImage", "iiiip", a -> images.get(i(a, 0), i(a, 1), i(a, 2), i(a, 3), p(a, 4)));
        does("glGenerateMipmap", "i", a -> images.shrink(i(a, 0)));
        does("glCopyTexSubImage2D", "iiiiiiii", a -> copyHere(i(a, 0), i(a, 1), i(a, 2), i(a, 3), i(a, 4), i(a, 5), i(a, 6), i(a, 7)));
        does("glCopyTexImage2D", "iiiiiiii", a -> {
            images.room(i(a, 0), i(a, 2), i(a, 1), i(a, 5), i(a, 6), 1);
            copyHere(i(a, 0), i(a, 1), 0, 0, i(a, 3), i(a, 4), i(a, 5), i(a, 6));
        });
        // those that can only be drawn to are nothing else here
        many("Renderbuffers", images::make, images::delete);
        does("glBindRenderbuffer", "ii", a -> images.store = i(a, 1));
        does("glRenderbufferStorage", "iiii", a -> images.room(GL30C.GL_RENDERBUFFER, i(a, 1), 0, i(a, 2), i(a, 3), 1));
        does("glRenderbufferStorageMultisample", "iiiii", a -> images.room(GL30C.GL_RENDERBUFFER, i(a, 2), 0, i(a, 3), i(a, 4), 1));

        // memory
        many("Buffers", memory::make, memory::delete);
        does("glBindBuffer", "ii", a -> memory.bind(i(a, 0), i(a, 1)));
        does("glBindBufferBase", "iii", a -> memory.part(i(a, 0), i(a, 1), i(a, 2), 0, -1));
        does("glBindBufferRange", "iiipp", a -> memory.part(i(a, 0), i(a, 1), i(a, 2), p(a, 3), p(a, 4)));
        does("glBufferData", "ippi", a -> memory.fill(i(a, 0), p(a, 1), p(a, 2), i(a, 3)));
        does("glBufferSubData", "ippp", a -> memory.put(i(a, 0), p(a, 1), p(a, 2), p(a, 3)));
        does("glGetBufferSubData", "ippp", a -> memory.get(i(a, 0), p(a, 1), p(a, 2), p(a, 3)));
        does("glCopyBufferSubData", "iippp", a -> memory.copy(i(a, 0), i(a, 1), p(a, 2), p(a, 3), p(a, 4)));
        gives("glMapBuffer", "pii", a -> memory.map(i(a, 0), 0, -1, i(a, 1) == GL15C.GL_READ_ONLY ? GL30C.GL_MAP_READ_BIT
                : i(a, 1) == GL15C.GL_WRITE_ONLY ? GL30C.GL_MAP_WRITE_BIT : GL30C.GL_MAP_READ_BIT | GL30C.GL_MAP_WRITE_BIT));
        gives("glMapBufferRange", "pippi", a -> memory.map(i(a, 0), p(a, 1), p(a, 2), i(a, 3)));
        does("glFlushMappedBufferRange", "ipp", a -> {});
        gives("glUnmapBuffer", "zi", a -> {
            memory.unmap(i(a, 0));
            return 1;
        });
        does("glGetBufferParameteriv", "iip", a -> MemoryUtil.memPutInt(p(a, 2), i(a, 1) == GL15C.GL_BUFFER_SIZE ? memory.size(i(a, 0)) : 0));

        // how things are drawn
        does("glEnable", "i", a -> on(i(a, 0), true));
        does("glDisable", "i", a -> on(i(a, 0), false));
        gives("glIsEnabled", "zi", a -> on(i(a, 0)) ? 1 : 0);
        does("glBlendFunc", "ii", a -> mix(i(a, 0), i(a, 1), i(a, 0), i(a, 1)));
        does("glBlendFuncSeparate", "iiii", a -> mix(i(a, 0), i(a, 1), i(a, 2), i(a, 3)));
        does("glBlendEquation", "i", a -> sum[0] = sum[1] = i(a, 0));
        does("glBlendEquationSeparate", "ii", a -> {
            sum[0] = i(a, 0);
            sum[1] = i(a, 1);
        });
        does("glDepthFunc", "i", a -> depthTest = i(a, 0));
        does("glDepthMask", "z", a -> depthWrites = z(a, 0));
        does("glColorMask", "zzzz", a -> colors = (z(a, 0) ? 1 : 0) | (z(a, 1) ? 2 : 0) | (z(a, 2) ? 4 : 0) | (z(a, 3) ? 8 : 0));
        does("glCullFace", "i", a -> face = i(a, 0));
        does("glFrontFace", "i", a -> front = i(a, 0));
        does("glPolygonMode", "ii", a -> lines = i(a, 1));
        does("glPolygonOffset", "ff", a -> {
            push[0] = f(a, 0);
            push[1] = f(a, 1);
        });
        does("glScissor", "iiii", a -> { for (int i = 0; i < 4; i++) cut[i] = i(a, i); });
        does("glViewport", "iiii", a -> {
            for (int i = 0; i < 4; i++) whole[i] = i(a, i);
            wholeSet = true;
        });
        does("glClearColor", "ffff", a -> { for (int i = 0; i < 4; i++) empty[i] = f(a, i); });
        does("glClearDepth", "d", a -> emptyDepth = d(a, 0));
        does("glClearDepthf", "f", a -> emptyDepth = f(a, 0));
        does("glClear", "i", a -> clear((i(a, 0) & GL11C.GL_COLOR_BUFFER_BIT) != 0, (i(a, 0) & GL11C.GL_DEPTH_BUFFER_BIT) != 0, argb(empty), emptyDepth));
        does("glClearBufferfv", "iip", a -> {
            long from = p(a, 2);
            if (i(a, 0) == GL11C.GL_DEPTH) clear(false, true, 0, MemoryUtil.memGetFloat(from));
            else if (i(a, 0) == GL11C.GL_COLOR && i(a, 1) == 0)
                clear(true, false, argb(MemoryUtil.memGetFloat(from), MemoryUtil.memGetFloat(from + 4), MemoryUtil.memGetFloat(from + 8), MemoryUtil.memGetFloat(from + 12)), 0);
        });
        does("glClearBufferfi", "iifi", a -> clear(false, true, 0, f(a, 2)));
        gives("glGetError", "i", a -> 0);
        does("glFinish", "", a -> {});
        does("glFlush", "", a -> {});

        // what's drawn to
        many("Framebuffers", () -> {
            int id = number();
            places.put(id, new Place());
            return id;
        }, id -> {
            places.remove(id);
            if (to == id) to = 0;
            if (from == id) from = 0;
        });
        does("glBindFramebuffer", "ii", a -> {
            int target = i(a, 0), id = i(a, 1);
            if (id != 0 && !places.containsKey(id)) places.put(id, new Place());
            if (target != GL30C.GL_READ_FRAMEBUFFER) to = id;
            if (target != GL30C.GL_DRAW_FRAMEBUFFER) from = id;
        });
        does("glFramebufferTexture2D", "iiiii", a -> hang(i(a, 0), i(a, 1), i(a, 3), i(a, 4)));
        does("glFramebufferTexture", "iiii", a -> hang(i(a, 0), i(a, 1), i(a, 2), i(a, 3)));
        does("glFramebufferRenderbuffer", "iiii", a -> hang(i(a, 0), i(a, 1), i(a, 3), 0));
        gives("glCheckFramebufferStatus", "ii", a -> GL30C.GL_FRAMEBUFFER_COMPLETE);
        does("glDrawBuffer", "i", a -> { if (places.get(to) instanceof Place p) p.drawn = i(a, 0) - GL30C.GL_COLOR_ATTACHMENT0; });
        does("glDrawBuffers", "ip", a -> { if (places.get(to) instanceof Place p) p.drawn = i(a, 0) == 0 ? -1 : MemoryUtil.memGetInt(p(a, 1)) - GL30C.GL_COLOR_ATTACHMENT0; });
        does("glReadBuffer", "i", a -> { if (places.get(from) instanceof Place p) p.read = i(a, 0) - GL30C.GL_COLOR_ATTACHMENT0; });
        does("glGetFramebufferAttachmentParameteriv", "iiip", a -> {
            Place p = places.get(i(a, 0) == GL30C.GL_READ_FRAMEBUFFER ? from : to);
            int n = p == null ? 0 : i(a, 1) == GL30C.GL_DEPTH_ATTACHMENT || i(a, 1) == GL30C.GL_DEPTH_STENCIL_ATTACHMENT ? p.depth : p.colors[Math.clamp(i(a, 1) - GL30C.GL_COLOR_ATTACHMENT0, 0, 7)];
            MemoryUtil.memPutInt(p(a, 3), i(a, 2) == GL30C.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE ? n == 0 ? 0 : GL11C.GL_TEXTURE : i(a, 2) == GL30C.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME ? n : 0);
        });
        does("glBlitFramebuffer", "iiiiiiiiii", a -> blit(new int[]{i(a, 0), i(a, 1), i(a, 2), i(a, 3)}, new int[]{i(a, 4), i(a, 5), i(a, 6), i(a, 7)}, i(a, 8), i(a, 9) == GL11C.GL_LINEAR));
        does("glReadPixels", "iiiiiip", a -> {
            boolean far = i(a, 4) == GL11C.GL_DEPTH_COMPONENT || i(a, 4) == GL30C.GL_DEPTH_STENCIL;
            GlImages.Image image = part(from, far, true);
            if (image != null) images.get(image, mip(from, far, true), i(a, 0), i(a, 1), i(a, 2), i(a, 3), i(a, 4), i(a, 5), p(a, 6));
        });

        // shaders
        gives("glCreateShader", "ii", a -> shaders.makeShader(i(a, 0)));
        does("glDeleteShader", "i", a -> shaders.deleteShader(i(a, 0)));
        does("glShaderSource", "iipp", a -> shaders.text(i(a, 0), i(a, 1), p(a, 2), p(a, 3)));
        does("glCompileShader", "i", a -> {});
        does("glGetShaderiv", "iip", a -> MemoryUtil.memPutInt(p(a, 2), i(a, 1) == GL20C.GL_COMPILE_STATUS ? 1 : 0));
        does("glGetShaderInfoLog", "iipp", a -> say(p(a, 2), p(a, 3), i(a, 1), ""));
        gives("glCreateProgram", "i", a -> shaders.make());
        does("glDeleteProgram", "i", a -> shaders.delete(i(a, 0)));
        does("glAttachShader", "ii", a -> shaders.attach(i(a, 0), i(a, 1)));
        does("glDetachShader", "ii", a -> { if (shaders.get(i(a, 0)) instanceof GlShaders.Program p) p.shaders.remove((Integer) i(a, 1)); });
        does("glBindAttribLocation", "iip", a -> { if (shaders.get(i(a, 0)) instanceof GlShaders.Program p) p.wanted.put(MemoryUtil.memUTF8(p(a, 2)), i(a, 1)); });
        does("glBindFragDataLocation", "iip", a -> {});
        does("glLinkProgram", "i", a -> shaders.link(i(a, 0)));
        does("glValidateProgram", "i", a -> {});
        does("glGetProgramiv", "iip", a -> {
            GlShaders.Program p = shaders.get(i(a, 0));
            MemoryUtil.memPutInt(p(a, 2), p == null ? 0 : switch (i(a, 1)) {
                case GL20C.GL_LINK_STATUS, GL20C.GL_VALIDATE_STATUS -> p.works ? 1 : 0;
                case GL20C.GL_INFO_LOG_LENGTH -> p.works ? 0 : NO.length() + 1;
                case GL20C.GL_ATTACHED_SHADERS -> p.shaders.size();
                case GL20C.GL_ACTIVE_UNIFORMS -> p.names.size();
                case GL20C.GL_ACTIVE_ATTRIBUTES -> p.corners.size();
                case GL31C.GL_ACTIVE_UNIFORM_BLOCKS -> p.blocks.size();
                default -> 0;
            });
        });
        does("glGetProgramInfoLog", "iipp", a -> say(p(a, 2), p(a, 3), i(a, 1), shaders.get(i(a, 0)) instanceof GlShaders.Program p && !p.works ? NO : ""));
        gives("glIsProgram", "zi", a -> shaders.get(i(a, 0)) == null ? 0 : 1);
        does("glUseProgram", "i", a -> shaders.now = shaders.get(i(a, 0)));
        gives("glGetUniformLocation", "iip", a -> shaders.where(i(a, 0), MemoryUtil.memUTF8(p(a, 1))));
        gives("glGetAttribLocation", "iip", a -> shaders.get(i(a, 0)) instanceof GlShaders.Program p ? p.corners.getOrDefault(MemoryUtil.memUTF8(p(a, 1)), -1) : -1);
        gives("glGetUniformBlockIndex", "iip", a -> shaders.block(i(a, 0), MemoryUtil.memUTF8(p(a, 1))));
        does("glUniformBlockBinding", "iii", a -> { if (shaders.get(i(a, 0)) instanceof GlShaders.Program p && i(a, 1) >= 0 && i(a, 1) < p.from.size()) p.from.set(i(a, 1), i(a, 2)); });
        long few = MemoryUtil.nmemAlloc(16);
        for (int n = 1; n <= 4; n++) {
            int parts = n;
            does("glUniform" + n + "f", "i" + "f".repeat(n), a -> {
                for (int i = 0; i < parts; i++) MemoryUtil.memPutFloat(few + i * 4L, f(a, i + 1));
                shaders.set(shaders.now, i(a, 0), 1, parts, true, few);
            });
            for (String kind : new String[]{"i", "ui"}) {
                does("glUniform" + n + kind, "i" + "i".repeat(n), a -> {
                    for (int i = 0; i < parts; i++) MemoryUtil.memPutInt(few + i * 4L, i(a, i + 1));
                    shaders.set(shaders.now, i(a, 0), 1, parts, false, few);
                });
                does("glUniform" + n + kind + "v", "iip", a -> shaders.set(shaders.now, i(a, 0), i(a, 1), parts, false, p(a, 2)));
            }
            does("glUniform" + n + "fv", "iip", a -> shaders.set(shaders.now, i(a, 0), i(a, 1), parts, true, p(a, 2)));
            if (n > 1) does("glUniformMatrix" + n + "fv", "iizp", a -> shaders.table(shaders.now, i(a, 0), i(a, 1), parts, z(a, 2), p(a, 3)));
        }

        // corners
        many("VertexArrays", () -> {
            int id = number();
            arrays.put(id, new Way());
            return id;
        }, id -> {
            Way w = arrays.remove(id);
            if (w == way) {
                way = arrays.get(0);
                wayId = 0;
            }
        });
        does("glBindVertexArray", "i", a -> {
            Way w = arrays.get(i(a, 0));
            if (w == null) return;
            way = w;
            wayId = i(a, 0);
        });
        does("glEnableVertexAttribArray", "i", a -> way.on(i(a, 0), true));
        does("glDisableVertexAttribArray", "i", a -> way.on(i(a, 0), false));
        does("glVertexAttribPointer", "iiizip", a -> way.set(i(a, 0), memory.corners, i(a, 1), i(a, 2), z(a, 3) ? 1 : 0, i(a, 4), p(a, 5)));
        does("glVertexAttribIPointer", "iiiip", a -> way.set(i(a, 0), memory.corners, i(a, 1), i(a, 2), 2, i(a, 3), p(a, 4)));
        does("glVertexAttribDivisor", "ii", a -> { if (i(a, 0) < CORNERS) way.each[i(a, 0)] = i(a, 1); });

        // drawing
        does("glDrawArrays", "iii", a -> draw(i(a, 0), i(a, 1), i(a, 2), 1, 0, 0, 0));
        does("glDrawArraysInstanced", "iiii", a -> draw(i(a, 0), i(a, 1), i(a, 2), i(a, 3), 0, 0, 0));
        does("glDrawElements", "iiip", a -> draw(i(a, 0), 0, i(a, 1), 1, i(a, 2), p(a, 3), 0));
        does("glDrawRangeElements", "iiiiip", a -> draw(i(a, 0), 0, i(a, 3), 1, i(a, 4), p(a, 5), 0));
        does("glDrawElementsInstanced", "iiipi", a -> draw(i(a, 0), 0, i(a, 1), i(a, 4), i(a, 2), p(a, 3), 0));
        does("glDrawElementsBaseVertex", "iiipi", a -> draw(i(a, 0), 0, i(a, 1), 1, i(a, 2), p(a, 3), i(a, 4)));
        does("glDrawElementsInstancedBaseVertex", "iiipii", a -> draw(i(a, 0), 0, i(a, 1), i(a, 4), i(a, 2), p(a, 3), i(a, 5)));
        does("glMultiDrawArrays", "ippi", a -> { for (int n = 0; n < i(a, 3); n++) draw(i(a, 0), MemoryUtil.memGetInt(p(a, 1) + n * 4L), MemoryUtil.memGetInt(p(a, 2) + n * 4L), 1, 0, 0, 0); });
        does("glMultiDrawElements", "ipipi", a -> { for (int n = 0; n < i(a, 4); n++) draw(i(a, 0), 0, MemoryUtil.memGetInt(p(a, 1) + n * 4L), 1, i(a, 2), MemoryUtil.memGetAddress(p(a, 3) + (long) n * Long.BYTES), 0); });

        // questions
        gives("glGetString", "pi", a -> switch (i(a, 0)) {
            case GL11C.GL_VENDOR -> text(gpu.card.vendor);
            case GL11C.GL_RENDERER -> text(gpu.card.name);
            // mods read the number at the start
            case GL11C.GL_VERSION -> text("3.3.0 Vulkan " + gpu.card.version + ", driver " + gpu.card.driver);
            case GL20C.GL_SHADING_LANGUAGE_VERSION -> text("3.30");
            default -> text("");
        });
        gives("glGetStringi", "pii", a -> text(""));
        does("glGetIntegerv", "ip", a -> {
            int[] is = get(i(a, 0));
            for (int i = 0; i < is.length; i++) MemoryUtil.memPutInt(p(a, 1) + i * 4L, is[i]);
        });
        does("glGetInteger64v", "ip", a -> {
            int[] is = get(i(a, 0));
            for (int i = 0; i < is.length; i++) MemoryUtil.memPutLong(p(a, 1) + i * 8L, is[i]);
        });
        does("glGetFloatv", "ip", a -> {
            if (i(a, 0) == GL11C.GL_COLOR_CLEAR_VALUE) for (int i = 0; i < 4; i++) MemoryUtil.memPutFloat(p(a, 1) + i * 4L, empty[i]);
            else {
                int[] is = get(i(a, 0));
                for (int i = 0; i < is.length; i++) MemoryUtil.memPutFloat(p(a, 1) + i * 4L, is[i]);
            }
        });
        does("glGetBooleanv", "ip", a -> {
            int[] is = get(i(a, 0));
            for (int i = 0; i < is.length; i++) MemoryUtil.memPutByte(p(a, 1) + i, (byte) (is[i] != 0 ? 1 : 0));
        });
        does("glGetIntegeri_v", "iip", a -> MemoryUtil.memPutInt(p(a, 2), i(a, 0) == GL31C.GL_UNIFORM_BUFFER_BINDING ? memory.blocks[Math.clamp(i(a, 1), 0, 35)] : 0));
        gives("glFenceSync", "pii", a -> 1);
        does("glDeleteSync", "p", a -> {});
        // whoever waits with these wants the card not to be far behind, and it never is
        gives("glClientWaitSync", "ipip", a -> GL32C.GL_ALREADY_SIGNALED);
        does("glWaitSync", "pip", a -> {});
        does("glGetSynciv", "piipp", a -> {
            if (p(a, 3) != 0) MemoryUtil.memPutInt(p(a, 3), 1);
            MemoryUtil.memPutInt(p(a, 4), GL32C.GL_SIGNALED);
        });
    }

    private static final String NO = "This shader doesn't work with Vulkan. The game's log says why.";
    private final Map<String, Long> said = new HashMap<>();

    /** Kept for good, like a driver does. */
    private long text(String s) { return said.computeIfAbsent(s, t -> MemoryUtil.memAddress(MemoryUtil.memUTF8(t))); }

    private static void say(long length, long to, int room, String what) {
        int n = room <= 0 ? 0 : Math.min(what.length(), room - 1);
        for (int i = 0; i < n; i++) MemoryUtil.memPutByte(to + i, (byte) what.charAt(i));
        if (room > 0) MemoryUtil.memPutByte(to + n, (byte) 0);
        if (length != 0) MemoryUtil.memPutInt(length, n);
    }

    // how things are drawn

    private boolean mixes, cuts, tests, culls, pushes, logic;
    private final int[] mix = {1, 0, 1, 0}, sum = {GL14C.GL_FUNC_ADD, GL14C.GL_FUNC_ADD}, cut = new int[4], whole = new int[4];
    private boolean wholeSet, depthWrites = true;
    private int depthTest = GL11C.GL_LESS, colors = 15, face = GL11C.GL_BACK, front = GL11C.GL_CCW, lines = GL11C.GL_FILL;
    private final float[] push = new float[2], empty = new float[4];
    private double emptyDepth = 1;

    private void on(int what, boolean on) {
        switch (what) {
            case GL11C.GL_BLEND -> mixes = on;
            case GL11C.GL_SCISSOR_TEST -> cuts = on;
            case GL11C.GL_DEPTH_TEST -> tests = on;
            case GL11C.GL_CULL_FACE -> culls = on;
            case GL11C.GL_POLYGON_OFFSET_FILL -> pushes = on;
            case GL11C.GL_COLOR_LOGIC_OP -> logic = on;
            default -> {}
        }
    }

    private boolean on(int what) {
        return switch (what) {
            case GL11C.GL_BLEND -> mixes;
            case GL11C.GL_SCISSOR_TEST -> cuts;
            case GL11C.GL_DEPTH_TEST -> tests;
            case GL11C.GL_CULL_FACE -> culls;
            case GL11C.GL_POLYGON_OFFSET_FILL -> pushes;
            case GL11C.GL_COLOR_LOGIC_OP -> logic;
            default -> false;
        };
    }

    private void mix(int a, int b, int c, int d) {
        mix[0] = a;
        mix[1] = b;
        mix[2] = c;
        mix[3] = d;
    }

    private int[] whole() {
        if (wholeSet) return whole;
        var window = Minecraft.getInstance().getWindow();
        return new int[]{0, 0, window.getWidth(), window.getHeight()};
    }

    private static int argb(float... c) { return part(c[3]) << 24 | part(c[0]) << 16 | part(c[1]) << 8 | part(c[2]); }

    private static int part(float c) { return Math.round(Math.clamp(c, 0F, 1F) * 255); }

    private int[] get(int what) {
        return switch (what) {
            case GL11C.GL_VIEWPORT -> whole();
            case GL11C.GL_SCISSOR_BOX -> cut;
            case GL11C.GL_MAX_TEXTURE_SIZE, GL30C.GL_MAX_RENDERBUFFER_SIZE -> new int[]{gpu.card.maxTexture};
            case GL11C.GL_MAX_VIEWPORT_DIMS -> new int[]{gpu.card.maxTexture, gpu.card.maxTexture};
            case GL20C.GL_MAX_TEXTURE_IMAGE_UNITS, GL20C.GL_MAX_COMBINED_TEXTURE_IMAGE_UNITS, GL20C.GL_MAX_VERTEX_TEXTURE_IMAGE_UNITS -> new int[]{UNITS};
            case GL20C.GL_MAX_VERTEX_ATTRIBS -> new int[]{CORNERS};
            case GL20C.GL_MAX_DRAW_BUFFERS, GL30C.GL_MAX_COLOR_ATTACHMENTS -> new int[]{8};
            case GL31C.GL_MAX_UNIFORM_BLOCK_SIZE -> new int[]{gpu.card.uniformRange};
            case GL31C.GL_UNIFORM_BUFFER_OFFSET_ALIGNMENT -> new int[]{gpu.card.uniformStep};
            case GL31C.GL_MAX_UNIFORM_BUFFER_BINDINGS -> new int[]{36};
            case GL30C.GL_MAJOR_VERSION, GL30C.GL_MINOR_VERSION -> new int[]{3};
            case GL32C.GL_CONTEXT_PROFILE_MASK -> new int[]{GL32C.GL_CONTEXT_CORE_PROFILE_BIT};
            case GL13C.GL_ACTIVE_TEXTURE -> new int[]{GL13C.GL_TEXTURE0 + images.unit};
            case GL11C.GL_TEXTURE_BINDING_2D -> new int[]{images.bound[images.unit]};
            case GL13C.GL_TEXTURE_BINDING_CUBE_MAP -> new int[]{images.boundCube[images.unit]};
            case GL33C.GL_SAMPLER_BINDING -> new int[]{images.looking[images.unit]};
            case GL30C.GL_RENDERBUFFER_BINDING -> new int[]{images.store};
            case GL30C.GL_DRAW_FRAMEBUFFER_BINDING -> new int[]{to};
            case GL30C.GL_READ_FRAMEBUFFER_BINDING -> new int[]{from};
            case GL20C.GL_CURRENT_PROGRAM -> new int[]{shaders.now == null ? 0 : shaders.now.id};
            case GL30C.GL_VERTEX_ARRAY_BINDING -> new int[]{wayId};
            case GL15C.GL_ARRAY_BUFFER_BINDING -> new int[]{memory.corners};
            case GL15C.GL_ELEMENT_ARRAY_BUFFER_BINDING -> new int[]{way.indices};
            case GL21C.GL_PIXEL_PACK_BUFFER_BINDING -> new int[]{memory.pack};
            case GL21C.GL_PIXEL_UNPACK_BUFFER_BINDING -> new int[]{memory.unpack};
            case GL31C.GL_UNIFORM_BUFFER_BINDING -> new int[]{memory.at(GL31C.GL_UNIFORM_BUFFER)};
            case GL14C.GL_BLEND_SRC_RGB, GL11C.GL_BLEND_SRC -> new int[]{mix[0]};
            case GL14C.GL_BLEND_DST_RGB, GL11C.GL_BLEND_DST -> new int[]{mix[1]};
            case GL14C.GL_BLEND_SRC_ALPHA -> new int[]{mix[2]};
            case GL14C.GL_BLEND_DST_ALPHA -> new int[]{mix[3]};
            case GL20C.GL_BLEND_EQUATION_RGB -> new int[]{sum[0]};
            case GL20C.GL_BLEND_EQUATION_ALPHA -> new int[]{sum[1]};
            case GL11C.GL_DEPTH_FUNC -> new int[]{depthTest};
            case GL11C.GL_DEPTH_WRITEMASK -> new int[]{depthWrites ? 1 : 0};
            case GL11C.GL_COLOR_WRITEMASK -> new int[]{colors & 1, colors >> 1 & 1, colors >> 2 & 1, colors >> 3 & 1};
            case GL11C.GL_CULL_FACE_MODE -> new int[]{face};
            case GL11C.GL_FRONT_FACE -> new int[]{front};
            case GL11C.GL_POLYGON_MODE -> new int[]{lines, lines};
            case GL11C.GL_BLEND, GL11C.GL_SCISSOR_TEST, GL11C.GL_DEPTH_TEST, GL11C.GL_CULL_FACE -> new int[]{on(what) ? 1 : 0};
            // whoever asks reads what's there, so something has to be
            default -> new int[]{images.store(what)};
        };
    }

    // what's drawn to

    private static final class Place {
        final int[] colors = new int[8], mips = new int[8];
        int depth, depthMip, drawn, read;
    }

    private final Int2ObjectOpenHashMap<Place> places = new Int2ObjectOpenHashMap<>();
    private int to, from;

    private void hang(int target, int where, int image, int mip) {
        Place p = places.get(target == GL30C.GL_READ_FRAMEBUFFER ? from : to);
        if (p == null) return;
        if (where == GL30C.GL_DEPTH_ATTACHMENT || where == GL30C.GL_DEPTH_STENCIL_ATTACHMENT) {
            p.depth = image;
            p.depthMip = mip;
        } else if (where >= GL30C.GL_COLOR_ATTACHMENT0 && where < GL30C.GL_COLOR_ATTACHMENT0 + 8) {
            p.colors[where - GL30C.GL_COLOR_ATTACHMENT0] = image;
            p.mips[where - GL30C.GL_COLOR_ATTACHMENT0] = mip;
        }
    }

    /** The picture that's drawn to or read there, or null. */
    private GlImages.@Nullable Image part(int place, boolean far, boolean reads) {
        if (place == 0) return far ? null : window(!reads);
        Place p = places.get(place);
        if (p == null) return null;
        int which = reads ? p.read : p.drawn;
        GlImages.Image i = images.image(far ? p.depth : which < 0 || which > 7 ? 0 : p.colors[which]);
        return i == null || i.is == null || i.is.isClosed() ? null : i;
    }

    private int mip(int place, boolean far, boolean reads) {
        Place p = places.get(place);
        return p == null ? 0 : far ? p.depthMip : p.mips[Math.clamp(reads ? p.read : p.drawn, 0, 7)];
    }

    private @Nullable View drawn(boolean far) {
        GlImages.Image i = part(to, far, false);
        if (i == null || i.is.getDepthOrLayers() > 1) return null;
        if ((i.is.usage() & GpuTexture.USAGE_RENDER_ATTACHMENT) == 0) return null;
        return images.view(i, mip(to, far, false));
    }

    private void clear(boolean color, boolean depth, int argb, double far) {
        if (commands.busy()) return;
        View c = drawn(false), d = drawn(true);
        if (c == null && d != null && depth) {
            if (!cuts) commands.clearDepthTexture(d.of, far);
            return;
        }
        color &= colors != 0;
        depth &= d != null && depthWrites;
        if (c == null || !color && !depth) return;
        int w = Targets.width(c, d), h = Targets.height(c, d);
        commands.fill(c, d, color, depth, argb, far, cuts ? cut[0] : 0, cuts ? cut[1] : 0, cuts ? cut[2] : w, cuts ? cut[3] : h);
    }

    private void blit(int[] a, int[] b, int what, boolean smooth) {
        if (a[0] == a[2] || a[1] == a[3] || b[0] == b[2] || b[1] == b[3]) return;
        for (int n = 0; n < 2; n++) {
            boolean far = n == 1;
            if ((what & (far ? GL11C.GL_DEPTH_BUFFER_BIT : GL11C.GL_COLOR_BUFFER_BIT)) == 0) continue;
            GlImages.Image x = part(from, far, true), y = part(to, far, false);
            if (x == null || y == null || far && x.is.kind != y.is.kind) continue;
            int mipX = mip(from, far, true), mipY = mip(to, far, false);
            int[] one = a.clone(), two = b.clone();
            // Vulkan doesn't take what's outside, OpenGL leaves it out
            for (int s = 0; s < 2; s++) {
                fit(one, two, s, s == 0 ? x.is.getWidth(mipX) : x.is.getHeight(mipX));
                fit(two, one, s, s == 0 ? y.is.getWidth(mipY) : y.is.getHeight(mipY));
                if (cuts) cut(two, one, s);
            }
            if (one[0] == one[2] || one[1] == one[3] || two[0] == two[2] || two[1] == two[3]) continue;
            commands.blit(x.is, mipX, one, y.is, mipY, two, smooth);
        }
    }

    /** Keeps one side of these inside, and the other in step with it. */
    private static void fit(int[] a, int[] b, int side, int most) { fit(a, b, side, 0, most); }

    private void cut(int[] a, int[] b, int side) { fit(a, b, side, cut[side], cut[side] + cut[side + 2]); }

    private static void fit(int[] a, int[] b, int side, int least, int most) {
        int from = a[side], to = a[side + 2], from2 = b[side], to2 = b[side + 2];
        int from1 = Math.clamp(from, least, Math.max(least, most)), to1 = Math.clamp(to, least, Math.max(least, most));
        if (from1 == from && to1 == to) return;
        double step = (double) (to2 - from2) / (to - from);
        a[side] = from1;
        a[side + 2] = to1;
        b[side] = (int) Math.round(from2 + (from1 - from) * step);
        b[side + 2] = (int) Math.round(from2 + (to1 - from) * step);
    }

    private void copyHere(int target, int mip, int x, int y, int left, int bottom, int width, int height) {
        GlImages.Image a = part(from, false, true), b = images.image(images.bound[images.unit]);
        if (a == null || b == null || b.is == null || target != GL11C.GL_TEXTURE_2D) return;
        int[] one = {left, bottom, left + width, bottom + height}, two = {x, y, x + width, y + height};
        for (int s = 0; s < 2; s++) {
            fit(one, two, s, s == 0 ? a.is.getWidth(mip(from, false, true)) : a.is.getHeight(mip(from, false, true)));
            fit(two, one, s, s == 0 ? b.is.getWidth(mip) : b.is.getHeight(mip));
        }
        if (one[0] < one[2] && one[1] < one[3]) commands.blit(a.is, mip(from, false, true), one, b.is, mip, two, false);
    }

    // the window

    private GlImages.@Nullable Image window;
    private @Nullable View shown;
    private boolean fresh, over;
    private int wide, high;

    /** What's in the window now. Nobody can draw to that itself, so it's a copy that goes there at the end of the frame. */
    private GlImages.@Nullable Image window(boolean draws) {
        // asked anew each frame, and not from the game, as Flashback has that believe in a smaller one while its editor is open
        if (wide == 0) {
            int[] a = new int[1], b = new int[1];
            GLFW.glfwGetFramebufferSize(Minecraft.getInstance().getWindow().handle(), a, b);
            wide = a[0];
            high = b[0];
        }
        int w = wide, h = high;
        if (w <= 0 || h <= 0) return null;
        if (window == null || window.is.getWidth(0) != w || window.is.getHeight(0) != h) {
            if (window != null) window.is.close();
            Texture t = new Texture(gpu.card, gpu.work, 15, "The window", TextureFormat.RGBA8, w, h, 1, 1);
            window = new GlImages.Image(t.glId(), t);
            fresh = false;
        }
        if (!fresh && shown != null && !shown.isClosed()) {
            commands.blit(shown.of, shown.baseMipLevel(), new int[]{0, 0, shown.getWidth(0), shown.getHeight(0)}, window.is, 0, new int[]{0, 0, w, h}, false);
            fresh = true;
        }
        over |= draws;
        return window;
    }

    /** The game shows this, over everything that was in the window. */
    void shown(View v) {
        shown = v;
        fresh = over = false;
    }

    /** The frame is over. What has to be shown instead when something was drawn over it. */
    @Nullable View window() {
        View out = over && window != null ? gpu.whole(window.is) : null;
        fresh = over = false;
        shown = null;
        wide = 0;
        return out;
    }

    // corners

    /** How corners are read: for each number that goes with one where it is and what kind it is. */
    private static final class Way {
        final boolean[] on = new boolean[CORNERS];
        final int[] buffer = new int[CORNERS], parts = new int[CORNERS], type = new int[CORNERS], as = new int[CORNERS], step = new int[CORNERS], each = new int[CORNERS];
        final long[] at = new long[CORNERS];
        int indices;

        void on(int i, boolean is) { if (i >= 0 && i < CORNERS) on[i] = is; }

        void set(int i, int from, int count, int kind, int how, int next, long start) {
            if (i < 0 || i >= CORNERS) return;
            buffer[i] = from;
            parts[i] = count == GL12BGRA ? 4 : count;
            type[i] = kind;
            as[i] = how;
            step[i] = next == 0 ? parts[i] * size(kind) : next;
            at[i] = start;
        }
    }

    private static final int GL12BGRA = 0x80E1;
    private final Int2ObjectOpenHashMap<Way> arrays = new Int2ObjectOpenHashMap<>();
    private Way way = new Way();
    private int wayId;

    void indices(int id) { way.indices = id; }

    int indices() { return way.indices; }

    private static int size(int type) {
        return switch (type) {
            case GL11C.GL_BYTE, GL11C.GL_UNSIGNED_BYTE -> 1;
            case GL11C.GL_SHORT, GL11C.GL_UNSIGNED_SHORT, GL30C.GL_HALF_FLOAT -> 2;
            default -> 4;
        };
    }

    /** What Vulkan calls it. Numbers are given as they are, as a part of the biggest one, or whole. */
    private static int kind(int type, int parts, int as) {
        int small = as == 1 ? 0 : as == 0 ? 2 : 4;
        // few cards read three small numbers at once, and there's always a fourth one
        int n = parts == 3 && size(type) < 4 ? 4 : parts;
        return switch (type) {
            case GL11C.GL_UNSIGNED_BYTE, GL11C.GL_BYTE -> new int[]{VK10.VK_FORMAT_R8_UNORM, VK10.VK_FORMAT_R8G8_UNORM, 0, VK10.VK_FORMAT_R8G8B8A8_UNORM}[n - 1] + small + (type == GL11C.GL_BYTE ? 1 : 0);
            case GL11C.GL_UNSIGNED_SHORT, GL11C.GL_SHORT -> new int[]{VK10.VK_FORMAT_R16_UNORM, VK10.VK_FORMAT_R16G16_UNORM, 0, VK10.VK_FORMAT_R16G16B16A16_UNORM}[n - 1] + small + (type == GL11C.GL_SHORT ? 1 : 0);
            case GL30C.GL_HALF_FLOAT -> new int[]{VK10.VK_FORMAT_R16_SFLOAT, VK10.VK_FORMAT_R16G16_SFLOAT, 0, VK10.VK_FORMAT_R16G16B16A16_SFLOAT}[n - 1];
            case GL11C.GL_UNSIGNED_INT -> new int[]{VK10.VK_FORMAT_R32_UINT, VK10.VK_FORMAT_R32G32_UINT, VK10.VK_FORMAT_R32G32B32_UINT, VK10.VK_FORMAT_R32G32B32A32_UINT}[n - 1];
            case GL11C.GL_INT -> new int[]{VK10.VK_FORMAT_R32_SINT, VK10.VK_FORMAT_R32G32_SINT, VK10.VK_FORMAT_R32G32B32_SINT, VK10.VK_FORMAT_R32G32B32A32_SINT}[n - 1];
            default -> new int[]{VK10.VK_FORMAT_R32_SFLOAT, VK10.VK_FORMAT_R32G32_SFLOAT, VK10.VK_FORMAT_R32G32B32_SFLOAT, VK10.VK_FORMAT_R32G32B32A32_SFLOAT}[n - 1];
        };
    }

    // drawing

    private @Nullable Texture nowhere;

    private void draw(int mode, int first, int count, int copies, int type, long start, int corner) {
        GlShaders.Program p = shaders.now;
        if (p == null || !p.works || count <= 0 || copies <= 0 || commands.busy()) return;
        View c = drawn(false), d = drawn(true);
        if (c == null) {
            if (d == null) return;
            // only how far away things are, but Vulkan is told of a picture as well
            if (nowhere == null || nowhere.getWidth(0) != d.getWidth(0) || nowhere.getHeight(0) != d.getHeight(0)) {
                if (nowhere != null) nowhere.close();
                nowhere = new Texture(gpu.card, gpu.work, 15, "Nowhere", TextureFormat.RGBA8, d.getWidth(0), d.getHeight(0), 1, 1);
            }
            c = gpu.whole(nowhere);
        }

        // which buffers there are, and where in them each number of a corner is
        Way w = way;
        List<Buffer> buffers = new ArrayList<>();
        List<int[]> steps = new ArrayList<>();
        long[] starts = new long[CORNERS];
        int[][] found = new int[CORNERS][];
        for (int at : p.corners.values()) {
            if (at >= CORNERS || !w.on[at]) continue;
            Buffer b = memory.get(w.buffer[at]);
            if (b == null) continue;
            int slot = -1;
            for (int i = 0; i < steps.size(); i++) {
                int[] s = steps.get(i);
                long off = w.at[at] - starts[i];
                if (buffers.get(i) == b && s[1] == w.step[at] && s[2] == w.each[at] && off >= 0 && off < s[1]) slot = i;
            }
            if (slot < 0) {
                slot = steps.size();
                starts[slot] = w.at[at] / w.step[at] * w.step[at];
                steps.add(new int[]{slot + 2, w.step[at], w.each[at]});
                buffers.add(b);
            }
            found[at] = new int[]{slot + 2, kind(w.type[at], w.parts[at], w.as[at]), (int) (w.at[at] - starts[slot]), w.as[at] == 2 ? 1 : 0};
        }

        int[] m = mixes ? new int[]{factor(mix[0]), factor(mix[1]), sum(sum[0]), factor(mix[2]), factor(mix[3]), sum(sum[1])} : null;
        int cull = !culls ? VK10.VK_CULL_MODE_NONE : face == GL11C.GL_FRONT ? VK10.VK_CULL_MODE_FRONT_BIT : face == GL11C.GL_BACK ? VK10.VK_CULL_MODE_BACK_BIT : VK10.VK_CULL_MODE_FRONT_AND_BACK;
        int turn = front == GL11C.GL_CCW ? VK10.VK_FRONT_FACE_CLOCKWISE : VK10.VK_FRONT_FACE_COUNTER_CLOCKWISE;
        int shape = switch (mode) {
            case GL11C.GL_POINTS -> VK10.VK_PRIMITIVE_TOPOLOGY_POINT_LIST;
            case GL11C.GL_LINES -> VK10.VK_PRIMITIVE_TOPOLOGY_LINE_LIST;
            case GL11C.GL_LINE_STRIP, GL11C.GL_LINE_LOOP -> VK10.VK_PRIMITIVE_TOPOLOGY_LINE_STRIP;
            case GL11C.GL_TRIANGLE_STRIP -> VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_STRIP;
            case GL11C.GL_TRIANGLE_FAN -> VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_FAN;
            default -> VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST;
        };
        boolean far = tests && d != null;
        int compare = VK10.VK_COMPARE_OP_NEVER + depthTest - GL11C.GL_NEVER;
        float more = pushes ? push[0] : 0, less = pushes ? push[1] : 0;
        List<Integer> key = new ArrayList<>(List.of(shape, cull, turn, lines, far ? compare : -1, far && depthWrites ? 1 : 0, colors, logic ? 1 : 0, Float.floatToIntBits(more), Float.floatToIntBits(less)));
        if (m != null) for (int x : m) key.add(x);
        for (int i = 0; i < CORNERS; i++) if (found[i] != null) {
            key.add(1000 + i);
            for (int x : found[i]) key.add(x);
        }
        for (int[] s : steps) for (int x : s) key.add(x);
        Pipe pipe = p.pipes.get(key);
        if (pipe == null) {
            Map<String, Integer> names = p.corners;
            int[][] all = steps.toArray(new int[0][]);
            p.pipes.put(key, pipe = gpu.pipe(new Pipe.How("a mod's " + p.id, p.fitted[0], p.fitted[1], new Pipe.Corners() {
                @Override public int @Nullable [] find(String name, int numbers) {
                    Integer at = names.get(name);
                    int[] is = at == null || at >= CORNERS ? null : found[at];
                    return is == null || is[3] != 0 != (numbers != 0) ? null : new int[]{is[0], Pipe.signed(is[1], numbers), is[2]};
                }

                @Override public int[][] buffers() { return all; }
            }, shape, lines == GL11C.GL_LINE, cull, turn, less, more, far, far && depthWrites, compare, colors, m, logic, d == null ? 0 : d.of.kind)));
        }
        if (!pipe.valid) return;

        Buffer list = null;
        if (type != 0) {
            list = memory.get(w.indices);
            if (list == null) return;
            if (type == GL11C.GL_UNSIGNED_BYTE) {
                if (memory.read(w.indices) == null) return;
                Buffer small = list;
                var wide = MemoryUtil.memAlloc(count * 2);
                for (int i = 0; i < count; i++) wide.putShort(i * 2, (short) (MemoryUtil.memGetByte(small.at + start + i) & 255));
                list = gpu.filled(64, wide);
                MemoryUtil.memFree(wide);
                start = 0;
            }
            first = (int) (start / (type == GL11C.GL_UNSIGNED_INT ? 4 : 2));
        }

        GpuBufferSlice given = shaders.give(p);
        Pass pass = commands.draw(c, OptionalInt.empty(), d, OptionalDouble.empty());
        try {
            Draws to = commands.draws;
            to.pipe(pipe);
            if (given != null) to.buffer(Blocks.WHOLE, given);
            for (int i = 0; i < p.units.length; i++) {
                String name = p.numbers.pictures.get(i);
                boolean cube = p.cubes.contains(name);
                View v = images.seen(p.units[i], cube);
                if (v != null) to.texture(name, v, images.look(p.units[i], cube));
            }
            for (int i = 0; i < p.blocks.size(); i++) {
                int at = Math.clamp(p.from.get(i), 0, 35);
                Buffer b = memory.get(memory.blocks[at]);
                if (b != null) to.buffer(p.blocks.get(i), b.slice(memory.starts[at], memory.sizes[at] < 0 ? b.size() - memory.starts[at] : memory.sizes[at]));
            }
            if (cuts) to.area(cut[0], cut[1], cut[2], cut[3]);
            if (list != null) to.indices(list, type == GL11C.GL_UNSIGNED_INT ? VertexFormat.IndexType.INT : VertexFormat.IndexType.SHORT);
            int[] v = whole();
            to.draw(v[0], v[1], v[2], v[3], buffers.toArray(new Buffer[0]), Arrays.copyOf(starts, buffers.size()), corner, first, count, copies, list != null);
        } finally {
            pass.close();
        }
        if (type == GL11C.GL_UNSIGNED_BYTE) list.close();
    }

    private static int factor(int gl) {
        return switch (gl) {
            case GL11C.GL_ZERO -> VK10.VK_BLEND_FACTOR_ZERO;
            case GL11C.GL_SRC_COLOR -> VK10.VK_BLEND_FACTOR_SRC_COLOR;
            case GL11C.GL_ONE_MINUS_SRC_COLOR -> VK10.VK_BLEND_FACTOR_ONE_MINUS_SRC_COLOR;
            case GL11C.GL_DST_COLOR -> VK10.VK_BLEND_FACTOR_DST_COLOR;
            case GL11C.GL_ONE_MINUS_DST_COLOR -> VK10.VK_BLEND_FACTOR_ONE_MINUS_DST_COLOR;
            case GL11C.GL_SRC_ALPHA -> VK10.VK_BLEND_FACTOR_SRC_ALPHA;
            case GL11C.GL_ONE_MINUS_SRC_ALPHA -> VK10.VK_BLEND_FACTOR_ONE_MINUS_SRC_ALPHA;
            case GL11C.GL_DST_ALPHA -> VK10.VK_BLEND_FACTOR_DST_ALPHA;
            case GL11C.GL_ONE_MINUS_DST_ALPHA -> VK10.VK_BLEND_FACTOR_ONE_MINUS_DST_ALPHA;
            case GL11C.GL_SRC_ALPHA_SATURATE -> VK10.VK_BLEND_FACTOR_SRC_ALPHA_SATURATE;
            default -> VK10.VK_BLEND_FACTOR_ONE;
        };
    }

    private static int sum(int gl) {
        return switch (gl) {
            case GL14C.GL_FUNC_SUBTRACT -> VK10.VK_BLEND_OP_SUBTRACT;
            case GL14C.GL_FUNC_REVERSE_SUBTRACT -> VK10.VK_BLEND_OP_REVERSE_SUBTRACT;
            case GL14C.GL_MIN -> VK10.VK_BLEND_OP_MIN;
            case GL14C.GL_MAX -> VK10.VK_BLEND_OP_MAX;
            default -> VK10.VK_BLEND_OP_ADD;
        };
    }
}
