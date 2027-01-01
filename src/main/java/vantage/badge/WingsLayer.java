package vantage.badge;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.Items;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Draws {@link Wings}: each one is two flat pieces along a front bone, folding at the bone between them. The front bone is thick, with a blunt end in the back. */
public final class WingsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** A dot of the picture in blocks, before {@link #SIZE}. */
    private static final float DOT = 0.004047f;
    static final float ROOT_X = 435.5f, ROOT_Y = 276.5f;          // where the wing joins the back
    static final float WRIST_X = 198, WRIST_Y = 165.9f;           // the joint that folds
    static final float SPAR_X = 110.6f, SPAR_Y = 363.9f;          // the bottom end of the fold
    /** The front bone goes up in the picture; this much back and it points straight out, with the bone it folds along straight behind it. */
    private static final float BONE = (float) Math.toDegrees(Math.atan2(ROOT_Y - WRIST_Y, ROOT_X - WRIST_X));
    private static final float SIZE = 0.5f, LONGER = 1.31f;   // measured in KwamiX's video, like the way they flap
    /** They turn round a point on the front bone, this far out. They end there too, so they don't meet in the middle of the back. */
    private static final float INSIDE = 0.158f;
    /** The front bone, in dots: how far its end goes into the back, and half as thick as it is at the back, at the joint and at the far end. */
    private static final float INTO = 10, THICK = 13, MIDDLE = 10, THIN = 4;
    /** Half as wide as the front bone is in the pictures. */
    private static final float DRAWN = 5;
    static final float TIP_X = 48, TIP_Y = 96;                      // the front bone's far end
    private static final float FOLD_TOP = 235.9f, FOLD_BOTTOM = 105.2f, TOP = 80, BOTTOM = 376, INNER = 444, OUTER = 36;

    public WingsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> on) { super(on); }

    @Override public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState s, float yRot, float xRot) {
        Wings.Worn w = ((Wings.Wearer) s).vantage$wings();
        if (w == null || s.isInvisible || s.chestEquipment.is(Items.ELYTRA)) return;   // an elytra sits in the same place
        Wings.Design d = w.design();
        RenderType type = RenderTypes.entityTranslucent(w.tex());
        int lit = d.glow() ? 0xF000F0 : light;
        float flap = Wings.flapAt(s.ageInTicks), sweep = Wings.sweepAt(s.ageInTicks), fold = Wings.foldAt(s.ageInTicks), lie = 90 + Wings.tiltAt(s.ageInTicks);
        // A cape lifts when you move. The wings stay in the back, but go up to where the cape starts and beat above it, or it would cover them.
        float up = s.showCape && s.skin.cape() != null ? 6 + s.capeLean / 2 + s.capeFlap : 6, lift = Math.clamp((up - 6) / 70, 0f, 1f);
        flap += lift * (22 - 0.45f * flap);
        lie = Math.max(lie, Math.min(up, 110) + (up > 20 ? 25 : 8 + (up - 6) * 17 / 14));
        // They turn where they come out of the back, a little further out with armor or a cape on, which would cover part of them.
        float back = 0.154f + (s.chestEquipment.isEmpty() ? 0 : 0.03f) + (s.showCape && s.skin.cape() != null ? 0.03f : 0);
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);   // leans with the body
        for (int side = 1; side >= -1; side -= 2) {
            pose.pushPose();
            pose.translate(side * 0.092f, 0.034f - 0.04f * lift, back);
            pose.scale(SIZE, SIZE, SIZE);
            turn(pose, Axis.ZP.rotationDegrees(-side * flap));
            turn(pose, Axis.YP.rotationDegrees(-side * sweep));
            turn(pose, Axis.XP.rotationDegrees(lie));
            if (d.ourShape()) pose.translate(-side * INSIDE, 0, 0);
            turn(pose, Axis.ZP.rotationDegrees(side * BONE));
            float bx = WRIST_X - ROOT_X, by = WRIST_Y - ROOT_Y, bone = (float) Math.sqrt(bx * bx + by * by), end = INSIDE / DOT;
            bx /= bone;
            by /= bone;
            if (d.ourShape()) {
                // ends in a straight line across the bone; above the bone there's nothing in the picture
                float ex = ROOT_X + bx * end, ey = ROOT_Y + by * end;
                piece(pose, out, type, lit, side, FOLD_TOP, TOP, INNER, ey + (INNER - ex) * -bx / by, ex + (BOTTOM - ey) * -by / bx, BOTTOM, FOLD_BOTTOM, BOTTOM);
                bone(pose, out, type, lit, side, ex - bx * INTO, ey - by * INTO, WRIST_X, WRIST_Y, THICK, MIDDLE);
            } else piece(pose, out, type, lit, side, FOLD_TOP, TOP, INNER, TOP, INNER, BOTTOM, FOLD_BOTTOM, BOTTOM);
            float x = side * x(WRIST_X), y = y(WRIST_Y), ax = side * x(SPAR_X) - x, ay = y(SPAR_Y) - y, len = (float) Math.sqrt(ax * ax + ay * ay);
            pose.translate(x, y, 0);
            turn(pose, new Quaternionf().rotationAxis((float) Math.toRadians(-side * fold), ax / len, ay / len, 0));
            if (d.ourShape()) {   // the outer half is longer than in the picture, along the front bone
                turn(pose, Axis.ZP.rotationDegrees(-side * BONE));
                pose.scale(LONGER, 1, 1);
                turn(pose, Axis.ZP.rotationDegrees(side * BONE));
            }
            pose.translate(-x, -y, 0);
            piece(pose, out, type, lit, side, FOLD_TOP, TOP, FOLD_BOTTOM, BOTTOM, OUTER, BOTTOM, OUTER, TOP);
            if (d.ourShape()) bone(pose, out, type, lit, side, WRIST_X, WRIST_Y, TIP_X, TIP_Y, MIDDLE, THIN);
            pose.popPose();
        }
        pose.popPose();
    }

    /** 26.3 only turns with a matrix, the others take one too. */
    private static void turn(PoseStack pose, Quaternionf q) { pose.mulPose(new Matrix4f().rotation(q)); }

    private static float x(float u) { return (ROOT_X - u) * DOT; }

    private static float y(float v) { return (v - ROOT_Y) * DOT; }

    /** Four corners as dots of the picture: where they are and what's on them both come from that. */
    private static void piece(PoseStack pose, SubmitNodeCollector out, RenderType type, int light, int side, float... c) {
        out.submitCustomGeometry(pose, type, (at, to) -> {
            for (int n = 0; n < 8; n += 2) {
                int i = side > 0 ? 6 - n : n;   // the game lights a piece by the way round its corners go, so both go the same way
                to.addVertex(at, side * x(c[i]), y(c[i + 1]), 0).setColor(-1).setUv((c[i] - Wings.LEFT) / Wings.WIDE, (c[i + 1] - Wings.TOP) / Wings.HIGH)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, 0, 0, 1);
            }
        });
    }

    /** A thick bone between two dots of the picture, in the colours the picture has between them. from and to: half as thick as it is at each end. */
    private static void bone(PoseStack pose, SubmitNodeCollector out, RenderType type, int light, int side, float ax, float ay, float bx, float by, float from, float to) {
        float dx = bx - ax, dy = by - ay, len = (float) Math.sqrt(dx * dx + dy * dy), cx = -dy / len, cy = dx / len;   // c: across the bone
        out.submitCustomGeometry(pose, type, (at, v) -> {
            for (int f = 0; f < 4; f++) {
                int[] p = AROUND[f], q = AROUND[(f + 1) % 4];
                face(at, v, light, side, new float[][]{corner(ax, ay, cx, cy, from, p, -1), corner(ax, ay, cx, cy, from, q, 1), corner(bx, by, cx, cy, to, q, 1), corner(bx, by, cx, cy, to, p, -1)}, cx * (p[0] + q[0]), cy * (p[0] + q[0]), p[1] + q[1]);
            }
            for (int e = 0; e < 2; e++) {   // the two ends
                float x = e == 0 ? ax : bx, y = e == 0 ? ay : by, thick = e == 0 ? from : to, way = e == 0 ? -1 : 1;
                float[][] c = new float[4][];
                for (int k = 0; k < 4; k++) {
                    c[k] = corner(x, y, cx, cy, thick, AROUND[k], AROUND[k][0]);
                    float in = -way * (AROUND[k][1] + 1) * DRAWN;   // the picture next to the end, not past it
                    c[k][3] += dx / len * in;
                    c[k][4] += dy / len * in;
                }
                face(at, v, light, side, c, way * dx, way * dy, 0);
            }
        });
    }

    /** The corners round a bone: across it in the picture, and out of the picture. */
    private static final int[][] AROUND = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};

    /** Where a corner is, in dots, and then which dot of the picture is on it. */
    private static float[] corner(float x, float y, float cx, float cy, float thick, int[] at, int on) {
        return new float[]{x + cx * thick * at[0], y + cy * thick * at[0], thick * at[1], x + cx * DRAWN * on, y + cy * DRAWN * on};
    }

    /** One flat side of a bone, lit by where it looks: nx, ny in the picture, nz out of it. */
    private static void face(PoseStack.Pose at, com.mojang.blaze3d.vertex.VertexConsumer to, int light, int side, float[][] c, float nx, float ny, float nz) {
        nx *= -side;   // the picture runs towards the back, the wing away from it
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        float ux = -side * (c[1][0] - c[0][0]), uy = c[1][1] - c[0][1], uz = c[1][2] - c[0][2], wx = -side * (c[2][0] - c[0][0]), wy = c[2][1] - c[0][1], wz = c[2][2] - c[0][2];
        boolean round = (uy * wz - uz * wy) * nx + (uz * wx - ux * wz) * ny + (ux * wy - uy * wx) * nz > 0;
        for (int n = 0; n < 4; n++) {
            float[] p = c[round ? n : 3 - n];
            to.addVertex(at, side * x(p[0]), y(p[1]), p[2] * DOT).setColor(-1).setUv((p[3] - Wings.LEFT) / Wings.WIDE, (p[4] - Wings.TOP) / Wings.HIGH)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, nx / len, ny / len, nz / len);
        }
    }
}
