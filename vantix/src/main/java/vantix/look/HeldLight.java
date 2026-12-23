package vantix.look;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import vantix.config.Looks;

import java.util.Map;

/**
 * What you hold lights up the world around you. The shaders add it to the light of everything they draw, so no chunk is
 * ever built again for it and nothing about the world changes: mobs still spawn in the dark.
 *
 * Every shader that has light also has the fog, and where the clouds end is in there too, in whole blocks. The light goes
 * behind its decimal point, where the clouds don't notice.
 */
public final class HeldLight {
    private HeldLight() {}

    /** What shines that isn't a block. On its own, as the items may not be there yet when the shaders are read. */
    private static final class Shining {
        /** Sodium draws the world with shaders of its own. */
        static final boolean CANT = FabricLoader.getInstance().isModLoaded("sodium");
        private static final Map<Item, Integer> ITEMS = Map.of(Items.LAVA_BUCKET, 15, Items.BLAZE_ROD, 10, Items.BLAZE_POWDER, 7, Items.FIRE_CHARGE, 10,
                Items.GLOWSTONE_DUST, 8, Items.MAGMA_CREAM, 6, Items.NETHER_STAR, 8, Items.SPECTRAL_ARROW, 8, Items.GLOW_INK_SAC, 6);
    }

    /** Levels of light a second it grows and fades by when you change what you hold. */
    private static final float SPEED = 60;

    private static float now;
    private static long then;

    /** Puts the light into the fog, after everything else about the fog is known. */
    public static void put(FogData fog) {
        if (Shining.CANT) return;
        long time = System.nanoTime();
        float most = Math.min(1, (time - then) / 1e9f) * SPEED;
        then = time;
        float to = Looks.Things.HELD_LIGHT.on() ? held(Minecraft.getInstance().player) : 0;
        now += Math.clamp(to - now, -most, most);
        fog.cloudEnd = with(fog.cloudEnd, now);
    }

    /** Where the clouds end, with a light of up to 15 behind its decimal point. */
    static float with(float end, float light) {
        // farther than that there's no room for decimals, and no clouds either
        return (float) Math.floor(Math.min(end, 32768)) + Math.round(light * 8) / 128f;
    }

    private static int held(LocalPlayer player) {
        return player == null || player.isSpectator() ? 0 : Math.max(light(player.getMainHandItem(), player.isUnderWater()), light(player.getOffhandItem(), player.isUnderWater()));
    }

    private static int light(ItemStack stack, boolean wet) {
        if (stack.isEmpty()) return 0;
        if (!(stack.getItem() instanceof BlockItem block)) return wet && !stack.is(Items.GLOW_INK_SAC) ? 0 : Shining.ITEMS.getOrDefault(stack.getItem(), 0);
        BlockState state = block.getBlock().defaultBlockState();
        // what can't be placed in water, like a torch, doesn't burn there
        boolean out = wet && !state.canOcclude() && !state.hasProperty(BlockStateProperties.WATERLOGGED);
        return out ? 0 : state.getLightEmission();
    }

    /**
     * A vertex shader of the game, or of a pack, that takes the held light where that's brighter than the place: one less
     * with every block from the camera. Others are left as they are.
     */
    public static String shader(String source) {
        if (source == null || !LIT.matcher(source).find() || !source.contains("Sampler2") || !source.contains("ModelViewMat")
                || !source.contains("FogCloudsEnd") && !source.contains("fog.glsl")) return source;
        // some leave out light and fog together, as the one for text does in menus
        source = LIT.matcher(source).replaceFirst("$0\n#define VANTIX_LIT");
        var main = MAIN.matcher(source);
        if (!main.find()) return source;
        // the world and moving blocks add up where they are first
        var pos = PLACE.matcher(source);
        String place = pos.find() ? pos.group(1) : "Position";
        return source.substring(0, main.start()) + "#ifdef VANTIX_LIT\nivec2 vantix_held(ivec2 light) {\n"
                + "    float held = fract(FogCloudsEnd) * 256.0;\n"
                + "    if (held <= 0.0) return light;\n"
                + "    return ivec2(max(light.x, int(held - 16.0 * length((ModelViewMat * vec4(" + place + ", 1.0)).xyz))), light.y);\n"
                + "}\n#define UV2 vantix_held(UV2)\n#endif\n" + source.substring(main.start());
    }

    private static final java.util.regex.Pattern LIT = java.util.regex.Pattern.compile("\\bin\\s+ivec2\\s+UV2\\s*;"),
            MAIN = java.util.regex.Pattern.compile("(?m)^\\s*void\\s+main\\s*\\("), PLACE = java.util.regex.Pattern.compile("\\bvec3\\s+pos\\s*=\\s*([^;]+);");
}
