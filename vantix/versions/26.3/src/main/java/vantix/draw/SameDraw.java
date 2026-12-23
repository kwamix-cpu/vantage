package vantix.draw;

import it.unimi.dsi.fastutil.Hash;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;

/**
 * Finds the draw that a mob's part can be added to. The game compared everything about it with every draw so far, one by one.
 * Here the first few are looked at from the newest, and more than that are found by their number.
 */
public final class SameDraw {
    public static final int FEW = 6;
    public static final Hash.Strategy<PreparedRenderType> KEYS = new Hash.Strategy<>() {
        @Override public int hashCode(PreparedRenderType t) {
            return t == null ? 0 : (System.identityHashCode(t.pipeline()) * 31 + t.textures().hashCode()) * 31 + (t.dynamicTransforms() == null ? 0 : t.dynamicTransforms().hashCode());
        }

        @Override public boolean equals(PreparedRenderType a, PreparedRenderType b) { return a == b || a != null && b != null && same(a, b); }
    };

    private SameDraw() {}

    /** Cheapest first: the pipeline nearly always tells two apart. */
    public static boolean same(PreparedRenderType a, PreparedRenderType b) {
        return a.pipeline() == b.pipeline() && a.textures().equals(b.textures()) && java.util.Objects.equals(a.dynamicTransforms(), b.dynamicTransforms())
                && java.util.Objects.equals(a.oitPipelineSet(), b.oitPipelineSet()) && sameCut(a, b);
    }

    /** Whether both draw to the same part of the screen. The game told two equal cuts apart, which split draws for nothing. */
    private static boolean sameCut(PreparedRenderType a, PreparedRenderType b) {
        var s = a.scissorState();
        var t = b.scissorState();
        if (s == t) return true;
        if (s == null || t == null || s.enabled() != t.enabled()) return false;
        return !s.enabled() || s.x() == t.x() && s.y() == t.y() && s.width() == t.width() && s.height() == t.height();
    }
}
