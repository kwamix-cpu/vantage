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
        // A cape lifts when you move. The wings stay in the back, but go up to where the cape starts and beat above it, or it would cover them.
        float up = s.showCape && s.skin.cape() != null ? 6 + s.capeLean / 2 + s.capeFlap : 6, lift = Math.clamp((up - 6) / 70, 0f, 1f);
        flap += lift * (13 - 0.45f * (flap - 9));
        lie = Math.max(lie, Math.min(up, 110) + (up > 20 ? 25 : 8 + (up - 6) * 17 / 14));
        // They join at the collar, on the outside of what's worn. Further in or down, armor and a cape cover the inner half, and what's left seems to float behind you.
        boolean cape = s.showCape && s.skin.cape() != null, armor = !s.chestEquipment.isEmpty();
        float down = Math.max(0.01f, (0.08f - d.up() / 16f) * (1 - Math.min(1, lift * 1.5f))), y = down, z = armor ? 0.175f : 0.115f;
        if (cape) {   // a cape turns round its top edge, so there it never leaves the back
            double turned = Math.toRadians(Math.min(up, 110));
            float sin = (float) Math.sin(turned), cos = (float) Math.cos(turned), thick = 0.05f;
            y = (armor ? -0.053f : 0) + down * cos - thick * sin;
            z = (armor ? 0.194f : 0.125f) + down * sin + thick * cos;
        }
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);   // leans with the body
        for (int side = 1; side >= -1; side -= 2) {
            pose.pushPose();
            pose.translate(side * 0.09f, y, z);
            pose.scale(size, size, size);
            if (d.bone()) {   // the shoulder: goes straight into the back and doesn't flap
                pose.pushPose();
                turn(pose, Axis.XP.rotationDegrees(90));
                bar(pose, out, type, lit, side, new float[]{ROOT_X, ROOT_Y - 60, ROOT_X, ROOT_Y + 12}, new float[]{ROOT_X, ROOT_Y, WRIST_X, WRIST_Y}, 3.2f, 2.2f);
                pose.popPose();
            }
            turn(pose, Axis.YP.rotationDegrees(-side * d.sweep()));
            turn(pose, Axis.ZP.rotationDegrees(-side * flap));
            turn(pose, Axis.XP.rotationDegrees(lie));
            turn(pose, Axis.ZP.rotationDegrees(side * BONE));
            piece(pose, out, type, lit, side, FOLD_TOP, TOP, INNER, TOP, INNER, BOTTOM, FOLD_BOTTOM, BOTTOM);
            if (d.bone()) bone(pose, out, type, lit, side, ROOT_X, ROOT_Y, WRIST_X, WRIST_Y, 2, 1.1f);
            float wx = side * x(WRIST_X), wy = y(WRIST_Y), ax = side * x(SPAR_X) - wx, ay = y(SPAR_Y) - wy, len = (float) Math.sqrt(ax * ax + ay * ay);
            pose.translate(wx, wy, 0);
            turn(pose, new Quaternionf().rotationAxis((float) Math.toRadians(-side * fold), ax / len, ay / len, 0));
            pose.translate(-wx, -wy, 0);
            piece(pose, out, type, lit, side, FOLD_TOP, TOP, FOLD_BOTTOM, BOTTOM, OUTER, BOTTOM, OUTER, TOP);
            if (d.bone()) bone(pose, out, type, lit, side, WRIST_X, WRIST_Y, TIP_X, TIP_Y, 1.1f, 0.6f);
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

    /** The front bone from one dot of the picture to another, getting thinner, so a wing seen from its edge isn't a line. */
    private static void bone(PoseStack pose, SubmitNodeCollector out, RenderType type, int light, int side, float ax, float ay, float bx, float by, float thickA, float thickB) {
        float[] line = {ax, ay, bx, by};
        bar(pose, out, type, light, side, line, line, thickA, thickB);
    }

    /** A bar from one dot to another (x, y, x, y). Its color comes from the same or another line in the picture. */
    private static void bar(PoseStack pose, SubmitNodeCollector out, RenderType type, int light, int side, float[] l, float[] color, float thickA, float thickB) {
        float len = (float) Math.hypot(l[2] - l[0], l[3] - l[1]), px = -(l[3] - l[1]) / len * THICK, py = (l[2] - l[0]) / len * THICK, z = THICK * DOT;
        float[][] round = {{px, py, z}, {px, py, -z}, {-px, -py, -z}, {-px, -py, z}};
        out.submitCustomGeometry(pose, type, (at, to) -> {
            for (int f = 0; f < 6; f++) for (int n = 0; n < 4; n++) {
                int i = side > 0 ? 3 - n : n;
                boolean far = f == 5 || f < 4 && (i == 1 || i == 2);
                float[] c = round[f < 4 ? (f + i / 2) % 4 : f == 4 ? i : 3 - i];
                float in = far ? 0.9f : 0.25f, k = far ? thickB : thickA;
                to.addVertex(at, side * x(l[far ? 2 : 0] + c[0] * k), y(l[far ? 3 : 1] + c[1] * k), c[2] * k).setColor(-1)
                    .setUv((color[0] + (color[2] - color[0]) * in + c[0] * 0.2f) / Wings.W, (color[1] + (color[3] - color[1]) * in + c[1] * 0.2f) / Wings.H)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, 0, 0, 1);
            }
        });
    }
}
