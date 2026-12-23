package vantix.text;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;
import vantix.compat.Quads;
import vantix.config.Prefs;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Text that stays the same from frame to frame. The game works out the place of every letter again each time a name
 * tag or sign is drawn; here that is done once, and the letters' corners are kept and only moved to where the text is.
 */
public final class Words {
    private Words() {}

    /** Whoever draws text in the world: where it goes, how, and in how much light. */
    public interface Pen {
        VertexConsumer vantix$to(RenderType type);
        Matrix4fc vantix$pose();
        int vantix$light();
        Font.DisplayMode vantix$mode();
    }

    /** Kept text is worked out again after this long, so that a change nobody told us about shows. */
    private static final long OLD = 2_000_000_000L, UNUSED = 1_000_000_000L;
    private static final int MOST = 8192;

    private static final Map<Component, Name> NAMES = new HashMap<>();
    private static final Component[] SEEN = new Component[1024];
    private static final Name[] SEEN_NAMES = new Name[SEEN.length];
    private static final Reference2ObjectOpenHashMap<FormattedCharSequence, Lines> LINES = new Reference2ObjectOpenHashMap<>();
    private static final Matrix4f STILL = new Matrix4f();
    private static final Catcher CATCHER = new Catcher();
    private static long swept;
    private static long buffer;
    private static int room;

    private static final class Name {
        final long made = System.nanoTime();
        final FormattedCharSequence order;
        long used = made;
        int width = -1;

        Name(Component name) { order = name.getVisualOrderText(); }
    }

    private static final class Lines {
        long used;
        /** Whether it was asked for in an earlier frame too, which is when keeping it starts to pay. */
        boolean again;
        boolean changing;
        final List<Kept> kept = new ArrayList<>(2);
    }

    public static void forget() {
        if (!RenderSystem.isOnRenderThread()) return;
        clear();
        Laid.forget();
    }

    private static void clear() {
        Arrays.fill(SEEN, null);
        Arrays.fill(SEEN_NAMES, null);
        NAMES.clear();
        LINES.clear();
    }

    private static boolean on() { return Prefs.Performance.KEEP_TEXT.on() && RenderSystem.isOnRenderThread(); }

    private static void sweep(long now) {
        if (now - swept < UNUSED && NAMES.size() < MOST && LINES.size() < MOST) return;
        boolean full = now - swept < UNUSED;
        swept = now;
        if (full) {
            clear();
            return;
        }
        NAMES.values().removeIf(n -> now - n.used > UNUSED || now - n.made > OLD);
        LINES.values().removeIf(l -> now - l.used > UNUSED);
    }

    private static Name name(Component name) {
        long now = System.nanoTime();
        // the same name object is asked about several times a frame, and often in the next frame too
        int at = System.identityHashCode(name) & SEEN.length - 1;
        if (SEEN[at] == name && now - SEEN_NAMES[at].made < OLD) {
            SEEN_NAMES[at].used = now;
            return SEEN_NAMES[at];
        }
        sweep(now);
        Name n = NAMES.get(name);
        if (n == null) NAMES.put(name, n = new Name(name));
        n.used = now;
        SEEN[at] = name;
        SEEN_NAMES[at] = n;
        return n;
    }

    /** A name's letters in the order they are drawn: the same object for equal names. */
    public static FormattedCharSequence order(Component name) { return on() ? name(name).order : name.getVisualOrderText(); }

    public static int width(FormattedText text, Supplier<Integer> measure) {
        if (!(text instanceof Component c) || !on()) return measure.get();
        Name n = name(c);
        if (n.width < 0) n.width = measure.get();
        return n.width;
    }

    /** The text laid out, kept if it was asked for before. {@code outline} tells the outline of a text from the text. */
    public static Font.PreparedText lay(FormattedCharSequence text, float x, float y, int color, int back, boolean shadow, boolean empty, boolean outline,
            Supplier<Font.PreparedText> make) {
        if (!on()) return make.get();
        Lines l = lines(text);
        if (l == null) return make.get();
        int how = (shadow ? 1 : 0) | (empty ? 2 : 0) | (outline ? 4 : 0);
        Kept k = find(l, x, y, color, back, how);
        if (k == null) {
            k = new Kept(make.get(), x, y, color, back, how, l.used);
            l.kept.add(k);
        }
        return k;
    }

    private static @Nullable Lines lines(FormattedCharSequence text) {
        long now = System.nanoTime();
        sweep(now);
        Lines l = LINES.get(text);
        if (l == null) {
            LINES.put(text, l = new Lines());
            l.used = now;
            return null;
        }
        l.used = now;
        if (!l.again) {
            l.again = true;
            // letters that change by themselves
            l.changing = !text.accept((at, style, c) -> !style.isObfuscated());
        }
        return l.changing ? null : l;
    }

    private static @Nullable Kept find(Lines l, float x, float y, int color, int back, int how) {
        for (int i = 0; i < l.kept.size(); i++) {
            Kept k = l.kept.get(i);
            if (k.x != x || k.y != y || k.color != color || k.back != back || k.how != how) continue;
            if (l.used - k.made <= OLD) return k;
            l.kept.remove(i);
            return null;
        }
        // a text whose place or colour changes all the time
        if (l.kept.size() >= 8) l.kept.clear();
        return null;
    }

    /** Letters that are drawn the same way, one after the other. */
    private record Run(RenderType type, float[] corners, int[] colors) {}

    private static final class Kept implements Font.PreparedText {
        final Font.PreparedText text;
        final float x, y;
        final int color, back, how;
        final long made;
        /** For each way of drawing: the runs, or null for not asked yet. No runs at all when they can't be kept. */
        final Run[][] runs = new Run[Font.DisplayMode.values().length][];
        final boolean[] odd = new boolean[runs.length];

        Kept(Font.PreparedText text, float x, float y, int color, int back, int how, long made) {
            this.text = text;
            this.x = x;
            this.y = y;
            this.color = color;
            this.back = back;
            this.how = how;
            this.made = made;
        }

        @Override public @Nullable ScreenRectangle bounds() { return text.bounds(); }

        @Override public void visit(Font.GlyphVisitor to) {
            if (!(to instanceof Pen pen)) {
                text.visit(to);
                return;
            }
            int mode = pen.vantix$mode().ordinal();
            Run[] r = runs[mode];
            if (r == null && !odd[mode]) {
                r = runs[mode] = CATCHER.runs(text, pen.vantix$mode());
                odd[mode] = r == null;
            }
            if (r == null) {
                text.visit(to);
                return;
            }
            for (Run run : r) write(run, pen.vantix$to(run.type), pen.vantix$pose(), pen.vantix$light());
        }
    }

    private static void write(Run run, VertexConsumer to, Matrix4fc m, int light) {
        float[] c = run.corners;
        int n = run.colors.length;
        if (!Quads.takes(to)) {
            for (int i = 0, a = 0; i < n; i++, a += 5) to.addVertex(m, c[a], c[a + 1], c[a + 2]).setColor(run.colors[i]).setUv(c[a + 3], c[a + 4]).setLight(light);
            return;
        }
        if (n * Quads.LETTER > room) {
            room = n * Quads.LETTER * 2;
            buffer = MemoryUtil.nmemRealloc(buffer, room);
            if (buffer == 0) throw new OutOfMemoryError("Vantix text buffer");
        }
        float ax = m.m00(), ay = m.m01(), az = m.m02(), bx = m.m10(), by = m.m11(), bz = m.m12();
        float cx = m.m20(), cy = m.m21(), cz = m.m22(), dx = m.m30(), dy = m.m31(), dz = m.m32();
        long p = buffer;
        for (int i = 0, a = 0; i < n; i++, a += 5, p += Quads.LETTER) {
            float x = c[a], y = c[a + 1], z = c[a + 2];
            Quads.letter(p, ax * x + bx * y + cx * z + dx, ay * x + by * y + cy * z + dy, az * x + bz * y + cz * z + dz, run.colors[i], c[a + 3], c[a + 4], light);
        }
        Quads.pushLetters(to, buffer, n);
    }

    /** Takes down what the game draws. */
    private static final class Catcher implements VertexConsumer, Font.GlyphVisitor {
        private final List<Run> runs = new ArrayList<>();
        private Font.DisplayMode mode = Font.DisplayMode.NORMAL;
        private @Nullable RenderType type;
        private float[] corners = new float[1280];
        private int[] colors = new int[256];
        private int count;
        private boolean odd;

        Run @Nullable [] runs(Font.PreparedText text, Font.DisplayMode mode) {
            this.mode = mode;
            odd = false;
            type = null;
            count = 0;
            runs.clear();
            try {
                text.visit(this);
                end();
                return odd ? null : runs.toArray(Run[]::new);
            } finally {
                runs.clear();
                type = null;
            }
        }

        private void end() {
            if (count % 4 != 0) odd = true;
            if (type != null && count > 0) {
                runs.add(new Run(type, Arrays.copyOf(corners, count * 5), Arrays.copyOf(colors, count)));
            }
            count = 0;
        }

        private void take(TextRenderable what) {
            RenderType t = what.renderType(mode);
            if (t != type) {
                end();
                type = t;
                odd |= !Quads.letters(t);
            }
            what.render(STILL, this, 0, false);
        }

        @Override public void acceptGlyph(TextRenderable.Styled glyph) { take(glyph); }
        @Override public void acceptEffect(TextRenderable effect) { take(effect); }

        @Override public VertexConsumer addVertex(float x, float y, float z) {
            if (count == colors.length) {
                corners = Arrays.copyOf(corners, corners.length * 2);
                colors = Arrays.copyOf(colors, count * 2);
            }
            int a = count++ * 5;
            corners[a] = x;
            corners[a + 1] = y;
            corners[a + 2] = z;
            colors[count - 1] = -1;
            return this;
        }

        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return setColor(a << 24 | r << 16 | g << 8 | b); }

        @Override public VertexConsumer setColor(int color) {
            colors[count - 1] = color;
            return this;
        }

        @Override public VertexConsumer setUv(float u, float v) {
            corners[count * 5 - 2] = u;
            corners[count * 5 - 1] = v;
            return this;
        }

        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        // only some versions ask for this one
        public VertexConsumer setUv3(float u, float v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
        @Override public VertexConsumer setLineWidth(float width) { return this; }
    }
}
