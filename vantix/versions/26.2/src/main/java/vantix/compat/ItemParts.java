package vantix.compat;

import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;
import vantix.hud.MovingItems;

import java.util.List;

/** What an item that is about to be drawn is made of. */
public final class ItemParts {
    private ItemParts() {}

    /** See {@link MovingItems}. */
    public static int why(ItemStackRenderState item) {
        int why = 0;
        for (int i = 0; i < item.activeLayerCount; i++) {
            var l = item.layers[i];
            if (l.specialRenderer != null) return MovingItems.OTHER;
            if (l.foilType != ItemStackRenderState.FoilType.NONE) why |= MovingItems.SHINE;
            if ((why & MovingItems.TEXTURE) != 0) continue;
            for (BakedQuad q : l.prepareQuadList()) {
                if (!q.materialInfo().sprite().contents().isAnimated()) continue;
                why |= MovingItems.TEXTURE;
                break;
            }
        }
        return why == 0 ? MovingItems.OTHER : why;
    }

    /**
     * Left, top, right and bottom of the texture, when all there is to see of the item is one face with one texture that
     * fills the slot. Its shine can then be drawn on its own and looks the same.
     */
    public static float @Nullable [] shine(ItemStackRenderState item) {
        if (item.activeLayerCount != 1) return null;
        var l = item.layers[0];
        if (l.usesBlockLight || l.foilType != ItemStackRenderState.FoilType.STANDARD || !flat(l.itemTransform) || (l.localTransform.properties() & org.joml.Matrix4fc.PROPERTY_IDENTITY) == 0) return null;
        List<BakedQuad> quads = l.prepareQuadList();
        float[] all = null;
        for (int i = 0; i < quads.size(); i++) {
            BakedQuad q = quads.get(i);
            // what is seen in a slot faces south, and every other side is seen from its edge
            if (q.direction() != Direction.SOUTH) continue;
            if (all != null) return null;
            all = new float[4];
            for (int c = 0; c < 4; c++) {
                float x = q.position(c).x(), y = q.position(c).y();
                if (x != 0 && x != 1 || y != 0 && y != 1) return null;
                float u = UVPair.unpackU(q.packedUV(c)), v = UVPair.unpackV(q.packedUV(c));
                if (x == 0) all[0] = u; else all[2] = u;
                if (y == 1) all[1] = v; else all[3] = v;
            }
        }
        return all;
    }

    private static boolean flat(ItemTransform t) {
        return t == ItemTransform.NO_TRANSFORM || t.rotation().equals(0, 0, 0) && t.translation().equals(0, 0, 0) && t.scale().equals(1, 1, 1);
    }

    /** With or without the shine, for an item that {@link #shine} said yes to. */
    public static void shines(ItemStackRenderState item, boolean on) {
        item.layers[0].foilType = on ? ItemStackRenderState.FoilType.STANDARD : ItemStackRenderState.FoilType.NONE;
    }
}
