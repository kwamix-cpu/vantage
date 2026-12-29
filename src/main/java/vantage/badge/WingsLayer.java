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
    private static final float SIZE = 0.5f, LONGER = 1.31f;   // measured in KwamiX's video, like the way they flap
    /** They turn round a point on the front bone, this far out. What's further in is inside the body. */
    private static final float INSIDE = 0.158f;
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
            pose.translate(-side * INSIDE, 0, 0);
            turn(pose, Axis.ZP.rotationDegrees(side * BONE));
            piece(pose, out, type, lit, side, FOLD_TOP, TOP, INNER, TOP, INNER, BOTTOM, FOLD_BOTTOM, BOTTOM);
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
}
