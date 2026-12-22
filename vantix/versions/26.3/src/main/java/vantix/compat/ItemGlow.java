package vantix.compat;

import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import vantix.ctm.Rules;

import java.util.ArrayList;
import java.util.List;

/** The glowing parts of an item's textures, on top of the rest of it. */
public final class ItemGlow {
    private ItemGlow() {}

    /** The same list when nothing on it glows. */
    public static List<BakedQuad> with(List<BakedQuad> quads) {
        Rules rules = Rules.now();
        if (rules == null || rules.nothing() || rules.glow == null) return quads;
        List<BakedQuad> all = null;
        for (BakedQuad q : quads) {
            TextureAtlasSprite from = q.materialInfo().sprite(), to = rules.glow(from);
            if (to == null) continue;
            if (all == null) all = new ArrayList<>(quads);
            all.add(lit(q, from, to));
        }
        return all == null ? quads : List.copyOf(all);
    }

    private static BakedQuad lit(BakedQuad q, TextureAtlasSprite from, TextureAtlasSprite to) {
        return new BakedQuad(q.position0(), q.position1(), q.position2(), q.position3(),
                move(q.packedUV0(), from, to), move(q.packedUV1(), from, to), move(q.packedUV2(), from, to), move(q.packedUV3(), from, to), q.direction(),
                BakedQuad.MaterialInfo.of(new Material.Baked(to, false), to.contents().transparency(), q.materialInfo().tintIndex(), Direction.UP, 15));
    }

    private static long move(long uv, TextureAtlasSprite from, TextureAtlasSprite to) {
        float u = (UVPair.unpackU(uv) - from.getU0()) / (from.getU1() - from.getU0()), v = (UVPair.unpackV(uv) - from.getV0()) / (from.getV1() - from.getV0());
        return UVPair.pack(to.getU0() + u * (to.getU1() - to.getU0()), to.getV0() + v * (to.getV1() - to.getV0()));
    }
}
