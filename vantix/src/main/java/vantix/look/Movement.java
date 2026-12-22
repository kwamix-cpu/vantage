package vantix.look;

import net.minecraft.resources.Identifier;
import vantix.config.BoolOption;
import vantix.config.Looks.Moving;

/** What a moving texture is part of, and whether that moves. */
public enum Movement {
    WATER(Moving.WATER), LAVA(Moving.LAVA), FIRE(Moving.FIRE), PORTAL(Moving.PORTAL), SCULK(Moving.SCULK), BLOCK(Moving.BLOCKS), OTHER(null);

    private final BoolOption option;

    Movement(BoolOption option) { this.option = option; }

    public boolean on() { return Moving.ALL.on() && (option == null || option.on()); }

    public static Movement of(Identifier texture) {
        String path = texture.getPath();
        if (!path.startsWith("block/")) return OTHER;
        String name = path.substring(6);
        if (name.startsWith("water_")) return WATER;
        if (name.startsWith("lava_")) return LAVA;
        if (name.contains("campfire") || name.startsWith("fire_") || name.startsWith("soul_fire_")) return FIRE;
        if (name.startsWith("nether_portal")) return PORTAL;
        return name.contains("sculk") ? SCULK : BLOCK;
    }

    /** A moving texture that knows what it's part of. */
    public interface Moves { void vantix$is(Movement what); }
}
