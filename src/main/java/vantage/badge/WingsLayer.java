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

/** Draws {@link Wings}: each one is two flat pieces, folding along the bone between them. */
public final class WingsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** A dot of the picture in blocks. Size 100 is half of that, as KwamiX's code has it. */
    private static final float DOT = 0.004047f;
    private static final float ROOT_X = 435.5f, ROOT_Y = 276.5f;          // where the wing joins the back
    private static final float WRIST_X = 198, WRIST_Y = 165.9f;           // the joint that folds
    private static final float SPAR_X = 110.6f, SPAR_Y = 363.9f;          // the bottom end of the fold
    private static final float FOLD_TOP = 235.9f, FOLD_BOTTOM = 105.2f, TOP = 80, BOTTOM = 376, INNER = 444, OUTER = 36;

    public WingsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> on) { super(on); }

    @Override public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState s, float yRot, float xRot) {
        Wings.Worn w = ((Wings.Wearer) s).vantage$wings();
        if (w == null || s.isInvisible || s.chestEquipment.is(Items.ELYTRA)) return;   // an elytra sits in the same place
        Wings.Design d = w.design();
        RenderType type = RenderTypes.entityTranslucent(w.tex());
        int lit = d.glow() ? 0xF000F0 : light;
        float flap = d.flapAt(s.ageInTicks), fold = d.foldAt(s.ageInTicks), size = 0.5f * d.size() / 100f;
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);   // leans with the body
        for (int side = 1; side >= -1; side -= 2) {
            pose.pushPose();
            pose.translate(side * 0.05f, 0.17f - d.up() / 16f, 0.26f);
            pose.scale(size, size, size);
            turn(pose, Axis.YP.rotationDegrees(-side * d.sweep()));
            turn(pose, Axis.ZP.rotationDegrees(-side * flap));
            turn(pose, Axis.XP.rotationDegrees(38));
            piece(pose, out, type, lit, side, FOLD_TOP, TOP, INNER, TOP, INNER, BOTTOM, FOLD_BOTTOM, BOTTOM);
            float x = side * x(WRIST_X), y = y(WRIST_Y), ax = side * x(SPAR_X) - x, ay = y(SPAR_Y) - y, len = (float) Math.sqrt(ax * ax + ay * ay);
            pose.translate(x, y, 0);
            turn(pose, new Quaternionf().rotationAxis((float) Math.toRadians(side * fold), ax / len, ay / len, 0));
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
                to.addVertex(at, side * x(c[i]), y(c[i + 1]), 0).setColor(-1).setUv(c[i] / Wings.W, c[i + 1] / Wings.H)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, 0, 0, 1);
            }
        });
    }
}
