package vantix.compat;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.caffeinemc.mods.sodium.api.texture.SpriteUtil;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;
import vantix.draw.Corners;
import vantix.mixin.RenderSetupAccessor;
import vantix.mixin.RenderTypeAccessor;
import vantix.mixin.TextureBindingAccessor;

/** The faces of an item's model, which the game keeps differently in each version. */
public final class Quads {
    private Quads() {}

    /** With it, textures only move while they're on screen. */
    private static final boolean SODIUM = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("sodium");

    public record Side(int id, float x, float y, float z) {}

    public static final Side[] SIDES = java.util.Arrays.stream(Direction.values())
            .map(d -> new Side(d.get3DDataValue(), d.getStepX(), d.getStepY(), d.getStepZ())).toArray(Side[]::new);

    /** Each corner's place and texture place, from {@code at}. */
    public static void corners(Object quad, float[] to, int at) {
        BakedQuad q = (BakedQuad) quad;
        for (int i = 0; i < 4; i++, at += 5) {
            Vector3fc p = q.position(i);
            to[at] = p.x();
            to[at + 1] = p.y();
            to[at + 2] = p.z();
            to[at + 3] = UVPair.unpackU(q.packedUV(i));
            to[at + 4] = UVPair.unpackV(q.packedUV(i));
        }
    }

    public static Direction side(Object quad) { return ((BakedQuad) quad).direction(); }

    public static int tint(Object quad) { return ((BakedQuad) quad).materialInfo().tintIndex(); }

    public static int glow(Object quad) { return ((BakedQuad) quad).materialInfo().lightEmission(); }

    public static int light(int light, int glow) { return net.minecraft.util.LightCoordsUtil.lightCoordsWithEmission(light, glow); }

    public static @Nullable Object type(Object quad) { return ((BakedQuad) quad).materialInfo().itemRenderType(); }

    /** The face's texture if it is an animated one. */
    public static @Nullable Object movingSprite(Object quad) {
        TextureAtlasSprite s = ((BakedQuad) quad).materialInfo().sprite();
        return s != null && (SODIUM ? SpriteUtil.INSTANCE.hasAnimation(s) : s.contents().isAnimated()) ? s : null;
    }

    /** Animated textures only move while something that shows them says so. */
    public static void keepMoving(Object sprite) {
        if (SODIUM) SpriteUtil.INSTANCE.markSpriteActive((TextureAtlasSprite) sprite);
        else ((vantix.draw.Moving) ((TextureAtlasSprite) sprite).contents()).vantix$seen();
    }

    /** Whether it can be handed many corners at once. */
    public static boolean takes(VertexConsumer to) { return Corners.takes(to); }

    public static void push(VertexConsumer to, long from, int corners) { ((Corners) to).vantix$add(from, corners, 36, DefaultVertexFormat.ENTITY); }

    /** How many bytes one corner of a letter takes. */
    public static final int LETTER = 28;

    /** Whether this draws letters the usual way. */
    public static boolean letters(RenderType type) {
        return type.format() == DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP && type.primitiveTopology() == com.mojang.blaze3d.PrimitiveTopology.QUADS;
    }

    public static void letter(long to, float x, float y, float z, int argb, float u, float v, int light) {
        MemoryUtil.memPutFloat(to, x);
        MemoryUtil.memPutFloat(to + 4, y);
        MemoryUtil.memPutFloat(to + 8, z);
        MemoryUtil.memPutInt(to + 12, argb & 0xFF00FF00 | argb >> 16 & 0xFF | (argb & 0xFF) << 16);
        MemoryUtil.memPutFloat(to + 16, u);
        MemoryUtil.memPutFloat(to + 20, v);
        MemoryUtil.memPutInt(to + 24, light);
    }

    public static void pushLetters(VertexConsumer to, long from, int corners) { ((Corners) to).vantix$add(from, corners, LETTER, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP); }

    /** The one texture this is drawn with, or null when it is moved about on the model or there is another. */
    public static @Nullable Identifier texture(RenderType type) {
        RenderSetupAccessor s = (RenderSetupAccessor) (Object) ((RenderTypeAccessor) type).vantix$state();
        Object texture = s.vantix$textures().size() == 1 && s.vantix$transform() == TextureTransform.DEFAULT_TEXTURING ? s.vantix$textures().get("Sampler0") : null;
        return texture instanceof TextureBindingAccessor t ? t.vantix$location() : null;
    }
}
