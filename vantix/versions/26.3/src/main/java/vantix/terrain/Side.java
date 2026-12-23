package vantix.terrain;

import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import vantix.draw.Moving;

/** One face of a block's model with what lighting it takes worked out before. */
final class Side {
    final float[] at = new float[12];
    final float[] uv = new float[8];
    /** How far it reaches: down, up, north, south, west and east, as the directions are numbered. */
    final float[] ends = new float[6];
    /** The colors of its corners, for models that have some. */
    int[] colors;
    int[] lights;
    /** Which group it goes in: 0, or 1 and on for what faces exactly one side. */
    int group;
    int face, tint, glow, layer;
    /** The side it's shaded as. */
    int shade;
    boolean emissive;
    Moving moving;
    /** Smaller than the block's side; on the block's side; parallel to it. */
    boolean partial, edge, flat;
    /** Null leaves it to the block. */
    Boolean smooth;

    static Side of(BakedQuad q) {
        Side s = new Side();
        for (int i = 0; i < 4; i++) {
            var p = q.position(i);
            s.at[i * 3] = p.x();
            s.at[i * 3 + 1] = p.y();
            s.at[i * 3 + 2] = p.z();
            s.uv[i * 2] = UVPair.unpackU(q.packedUV(i));
            s.uv[i * 2 + 1] = UVPair.unpackV(q.packedUV(i));
        }
        var m = q.materialInfo();
        s.face = q.direction().ordinal();
        s.tint = m.tintIndex();
        s.glow = m.lightEmission();
        s.layer = m.layer().ordinal();
        s.shade = m.shadeDirectionOverride() == null ? s.face : m.shadeDirectionOverride().ordinal();
        s.moving = m.sprite() != null && m.sprite().contents().isAnimated() ? (Moving) m.sprite().contents() : null;
        s.measure();
        return s;
    }

    static final ChunkSectionLayer[] LAYERS = ChunkSectionLayer.values();

    void measure() {
        float[] e = ends;
        e[0] = e[2] = e[4] = 32;
        e[1] = e[3] = e[5] = -32;
        for (int i = 0; i < 12; i += 3) {
            e[4] = Math.min(e[4], at[i]);
            e[5] = Math.max(e[5], at[i]);
            e[0] = Math.min(e[0], at[i + 1]);
            e[1] = Math.max(e[1], at[i + 1]);
            e[2] = Math.min(e[2], at[i + 2]);
            e[3] = Math.max(e[3], at[i + 2]);
        }
        partial = false;
        for (int d = 0; d < 6; d++) if (d >> 1 != face >> 1) partial |= (d & 1) == 0 ? e[d] >= 1e-4f : e[d] <= .9999f;
        int low = face & ~1;
        flat = e[low] == e[low + 1];
        edge = flat && ((face & 1) == 0 ? e[low] < 1e-4f : e[low + 1] > .9999f);
        group = flat && faces() ? face + 1 : 0;
    }

    /** Whether it really looks that way, by the order of its corners. */
    private boolean faces() {
        int a = switch (face >> 1) { case 0 -> 2; case 1 -> 0; default -> 1; }, b = (a + 1) % 3;
        float[] p = at;
        float turn = (p[6 + a] - p[a]) * (p[9 + b] - p[3 + b]) - (p[6 + b] - p[b]) * (p[9 + a] - p[3 + a]);
        return (face & 1) == 1 ? turn > 1e-6f : turn < -1e-6f;
    }
}
