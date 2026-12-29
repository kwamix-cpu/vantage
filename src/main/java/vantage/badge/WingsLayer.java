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
import org.joml.Vector3f;

/** Draws {@link Wings}: each one is two flat pieces along a front bone, folding at the bone between them. */
public final class WingsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** A dot of the picture in blocks, before {@link #SIZE}. */
    private static final float DOT = 0.004047f;
    static final float ROOT_X = 435.5f, ROOT_Y = 276.5f;          // where the wing joins the back
    static final float WRIST_X = 198, WRIST_Y = 165.9f;           // the joint that folds
    static final float SPAR_X = 110.6f, SPAR_Y = 363.9f;          // the bottom end of the fold
    /** The front bone goes up in the picture; this much back and it points straight out, with the bone it folds along straight behind it. */
    private static final float BONE = (float) Math.toDegrees(Math.atan2(ROOT_Y - WRIST_Y, ROOT_X - WRIST_X));
    private static final float SIZE = 0.43f;
    static final float TIP_X = 48, TIP_Y = 96, THICK = 7;           // the front bone's far end, and half its thickness
    private static final float FOLD_TOP = 235.9f, FOLD_BOTTOM = 105.2f, TOP = 80, BOTTOM = 376, INNER = 444, OUTER = 36;

    public WingsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> on) { super(on); }

    @Override public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState s, float yRot, float xRot) {
        Wings.Worn w = ((Wings.Wearer) s).vantage$wings();
        if (w == null || s.isInvisible || s.chestEquipment.is(Items.ELYTRA)) return;   // an elytra sits in the same place
        Wings.Design d = w.design();
        RenderType type = RenderTypes.entityTranslucent(w.tex());
        int lit = d.glow() ? 0xF000F0 : light;
        float flap = d.flapAt(s.ageInTicks), fold = d.foldAt(s.ageInTicks), lie = 90 * d.flat() / 100f + d.tiltAt(s.ageInTicks), size = SIZE * d.size() / 100f;
        // A cape lifts when you move: the wings ride on it, or it would cut through them.
        boolean cape = s.showCape && s.skin.cape() != null;
        float up = cape ? 6 + s.capeLean / 2 + s.capeFlap : 6, side2 = cape ? (float) Math.toRadians(s.capeLean2 / 2) : 0;
        Quaternionf back = new Quaternionf().rotateX((float) Math.toRadians(up)).rotateZ(side2).rotateY(-side2);
        float lift = Math.clamp((up - 6) / 70, 0f, 1f);
        flap += lift * (13 - 0.45f * (flap - 9));   // and beat above it
        lie = Math.max(lie, Math.min(up, 110) + 8);
        // They grow out of the back, through a cape hanging on it: the bone starts inside and comes out before it gets to the arms.
        float in = 0.012f + 0.05f * Math.min(1, d.sweep() / 18f);
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);   // leans with the body
        if (!s.chestEquipment.isEmpty()) pose.translate(0, -0.053f, 0.069f);   // as far out as a cape goes over armor
        for (int side = 1; side >= -1; side -= 2) {
            pose.pushPose();
            Vector3f root = new Vector3f(side * 0.1f, 0.16f - lift * 0.1f - d.up() / 16f, lift * 0.05f - (1 - lift) * in);   // just under the shoulders, so raised wings miss the head
            if (cape) back.transform(root);
            pose.translate(root.x, root.y, root.z + 0.125f);
            pose.scale(size, size, size);
            turn(pose, Axis.YP.rotationDegrees(-side * d.sweep()));
            turn(pose, Axis.ZP.rotationDegrees(-side * flap));
            turn(pose, Axis.XP.rotationDegrees(lie));
            turn(pose, Axis.ZP.rotationDegrees(side * BONE));
            piece(pose, out, type, lit, side, FOLD_TOP, TOP, INNER, TOP, INNER, BOTTOM, FOLD_BOTTOM, BOTTOM);
            if (d.bone()) bone(pose, out, type, lit, side, ROOT_X, ROOT_Y, WRIST_X, WRIST_Y);
            float x = side * x(WRIST_X), y = y(WRIST_Y), ax = side * x(SPAR_X) - x, ay = y(SPAR_Y) - y, len = (float) Math.sqrt(ax * ax + ay * ay);
            pose.translate(x, y, 0);
            turn(pose, new Quaternionf().rotationAxis((float) Math.toRadians(-side * fold), ax / len, ay / len, 0));
            pose.translate(-x, -y, 0);
            piece(pose, out, type, lit, side, FOLD_TOP, TOP, FOLD_BOTTOM, BOTTOM, OUTER, BOTTOM, OUTER, TOP);
            if (d.bone()) bone(pose, out, type, lit, side, WRIST_X, WRIST_Y, TIP_X, TIP_Y);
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
                to.addVertex(at, side * x(c[i]), y(c[i + 1]), 0).setColor(-1).setUv(c[i] / Wings.W, c[i + 1] / Wings.H)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, 0, 0, 1);
            }
        });
    }

    /** A thin bar from one dot of the picture to another, so a wing seen from its edge isn't a line. It takes its color from the bone in the picture. */
    private static void bone(PoseStack pose, SubmitNodeCollector out, RenderType type, int light, int side, float ax, float ay, float bx, float by) {
        float len = (float) Math.hypot(bx - ax, by - ay), px = -(by - ay) / len * THICK, py = (bx - ax) / len * THICK, z = THICK * DOT;
        float[][] round = {{px, py, z}, {px, py, -z}, {-px, -py, -z}, {-px, -py, z}};
        out.submitCustomGeometry(pose, type, (at, to) -> {
            for (int f = 0; f < 6; f++) for (int n = 0; n < 4; n++) {
                int i = side > 0 ? 3 - n : n;
                boolean far = f == 5 || f < 4 && (i == 1 || i == 2);
                float[] c = round[f < 4 ? (f + i / 2) % 4 : f == 4 ? i : 3 - i];
                float x = far ? bx : ax, y = far ? by : ay, in = far ? 0.9f : 0.1f;
                to.addVertex(at, side * x(x + c[0]), y(y + c[1]), c[2]).setColor(-1)
                    .setUv((ax + (bx - ax) * in + c[0] * 0.2f) / Wings.W, (ay + (by - ay) * in + c[1] * 0.2f) / Wings.H)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, 0, 0, 1);
            }
        });
    }
}
