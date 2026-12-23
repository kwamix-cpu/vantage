package vantix.look;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import org.joml.Vector3fc;

/**
 * The top and bottom of the post in a glass pane or iron bars can't be seen when another one stands on it, but the game draws them.
 * Only for the game's own models: a pack's may show them.
 */
public final class PaneEnds {
    private static final String[] MODELS = {
        "template_glass_pane_post", "template_glass_pane_side", "template_glass_pane_side_alt",
        "template_bars_cap", "template_bars_post_ends", "template_bars_side", "template_bars_side_alt",
        "iron_bars_cap", "iron_bars_post_ends", "iron_bars_side", "iron_bars_side_alt"
    };

    private PaneEnds() {}

    /** The neighbour that hides this side, or null if it's not the end of such a post. */
    public static Direction hiddenBy(Vector3fc from, Vector3fc to, Direction side) {
        if (side.getAxis() != Direction.Axis.Y || from.x() != 7 || from.z() != 7 || to.x() != 9 || to.z() != 9) return null;
        boolean whole = from.y() == 0 && to.y() == 16;
        // bars have a flat piece a hair inside the block instead
        boolean flat = from.y() == to.y() && (side == Direction.UP ? from.y() >= 15.99F : from.y() <= 0.01F);
        return (whole || flat) && plain() ? side : null;
    }

    private static boolean plain() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return false;
        for (String name : MODELS) {
            var file = mc.getResourceManager().getResource(Identifier.withDefaultNamespace("models/block/" + name + ".json"));
            if (file.isPresent() && !file.get().sourcePackId().equals("vanilla")) return false;
        }
        return true;
    }
}
