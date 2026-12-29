package vantage.badge;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;
import vantage.remote.Live;

import java.util.UUID;

/**
 * Verified players' Vantage capes move like cloth (1.3.18-beta.15): the game's stiff board, drawn as a strip of pieces that each lean
 * a little differently. How far it hangs back comes from the game, so it lifts, falls and swings to the side like every cape.
 */
public final class CapeWave {
    private CapeWave() {}

    /** What the game keeps about a player it's about to draw also says whether their cape waves. */
    public interface Wearer {
        boolean vantage$waves();

        void vantage$waves(boolean on);
    }

    static final int PIECES = 24;
    private static final float HALF = 5 / 16f, THICK = 1 / 16f;

    public static boolean of(UUID id) { return Live.waves(id) && Live.cape(id) != null; }

    /** True when the cape about to be drawn is a Vantage one that waves. A glowing player's outline needs the game's own cape. */
    public static boolean draws(AvatarRenderState s) {
        return ((Wearer) s).vantage$waves() && s.outlineColor == 0 && s.skin.cape() != null && s.skin.cape().texturePath().getNamespace().equals("vantage");
    }

    /**
     * How far each edge between two pieces leans back, in degrees, from the collar down.
     * hang: how far the game's own cape leans (6 standing still, about 48 at a run).
     */
    static float[] leans(float hang, float ticks) {
        float[] out = new float[PIECES + 1];
        float run = Math.clamp((hang - 6) / 42, 0f, 1f), more = Math.max(0, hang - 48);   // more: falling, or faster than a run
        for (int i = 0; i <= PIECES; i++) {
            float q = i / (float) PIECES, grow = (float) Math.pow(q, 0.7);
            double still = 6 + 9 * q + grow * (17 * Math.sin(5.2 * q - ticks * 0.13) + 4 * Math.sin(8.5 * q - ticks * 0.21 + 1));
            double fast = 38 + 30 * Math.min(1, q * 2.2) + grow * (38 * Math.sin(7.2 * q - ticks * 0.62) + 9 * Math.sin(11 * q - ticks * 0.95 + 2));
            out[i] = (float) Math.clamp(still + (fast - still) * run + more, 3, 165);   // never into the back
        }
        return out;
    }

    /** Draws it where the game was about to draw its own cape: the armor's room is already in the pose. */
    public static void draw(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState s, net.minecraft.client.model.player.PlayerModel body) {
        float[] a = leans(6 + s.capeLean / 2 + s.capeFlap, s.ageInTicks), y = new float[PIECES + 1], z = new float[PIECES + 1], sin = new float[PIECES + 1], cos = new float[PIECES + 1];
        for (int i = 0; i <= PIECES; i++) {
            double r = Math.toRadians(a[i]);
            sin[i] = (float) Math.sin(r);
            cos[i] = (float) Math.cos(r);
            if (i == 0) continue;
            double m = Math.toRadians((a[i] + a[i - 1]) / 2);
            y[i] = y[i - 1] + (float) Math.cos(m) / PIECES;
            z[i] = z[i - 1] + (float) Math.sin(m) / PIECES;
        }
        pose.pushPose();
        body.body.translateAndRotate(pose);
        pose.translate(0, 0, 0.125f);
        float side = (float) Math.toRadians(s.capeLean2 / 2);
        pose.mulPose(new Matrix4f().rotateY((float) -Math.PI).rotateZ(side).rotateY((float) Math.PI - side));
        out.submitCustomGeometry(pose, RenderTypes.entitySolid(s.skin.cape().texturePath()), (at, to) -> new Strip(at, to, light, y, z, sin, cos).draw());
        pose.popPose();
    }

    /** The cape's six sides, with the same places in its picture as the game's. y, z: its inside from the collar down; the outside is one dot further out. */
    private record Strip(PoseStack.Pose at, VertexConsumer to, int light, float[] y, float[] z, float[] sin, float[] cos) {
        void draw() {
            for (int i = 0, j = 1; j <= PIECES; i++, j++) {
                float v0 = 1 + 16f * i / PIECES, v1 = 1 + 16f * j / PIECES;
                out(HALF, i, 1, v0); out(HALF, j, 1, v1); out(-HALF, j, 11, v1); out(-HALF, i, 11, v0);
                in(-HALF, i, 12, v0); in(-HALF, j, 12, v1); in(HALF, j, 22, v1); in(HALF, i, 22, v0);
                dot(HALF, i, false, 0, v0, 1, 0, 0); dot(HALF, j, false, 0, v1, 1, 0, 0); dot(HALF, j, true, 1, v1, 1, 0, 0); dot(HALF, i, true, 1, v0, 1, 0, 0);
                dot(-HALF, i, true, 11, v0, -1, 0, 0); dot(-HALF, j, true, 11, v1, -1, 0, 0); dot(-HALF, j, false, 12, v1, -1, 0, 0); dot(-HALF, i, false, 12, v0, -1, 0, 0);
            }
            end(0, HALF, 1, 11, -1);
            end(PIECES, -HALF, 21, 11, 1);
        }

        private void out(float x, int i, float u, float v) { dot(x, i, true, u, v, 0, -sin[i], cos[i]); }

        private void in(float x, int i, float u, float v) { dot(x, i, false, u, v, 0, sin[i], -cos[i]); }

        /** The top or the bottom, starting on the side x. */
        private void end(int i, float x, float u, float u2, int down) {
            float ny = down * cos[i], nz = down * sin[i];
            dot(x, i, false, u, 0, 0, ny, nz); dot(x, i, true, u, 1, 0, ny, nz); dot(-x, i, true, u2, 1, 0, ny, nz); dot(-x, i, false, u2, 0, 0, ny, nz);
        }

        private void dot(float x, int i, boolean outside, float u, float v, float nx, float ny, float nz) {
            float t = outside ? THICK : 0;
            to.addVertex(at, x, y[i] - sin[i] * t, z[i] + cos[i] * t).setColor(-1).setUv(u / 64, v / 32).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, nx, ny, nz);
        }
    }
}
