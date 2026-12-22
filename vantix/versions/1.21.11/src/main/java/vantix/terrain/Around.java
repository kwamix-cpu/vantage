package vantix.terrain;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCopy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import net.minecraft.world.level.lighting.LightEngine;
import org.jspecify.annotations.Nullable;
import vantix.mixin.RegionAccessor;
import vantix.mixin.SectionCopyAccessor;

import java.util.Arrays;

/**
 * The blocks of a section and two more on each side, with how light they are. Looked up once each and kept in plain
 * arrays, because every face asks for up to a dozen of them.
 */
final class Around {
    static final int WIDE = 20, UP = WIDE * WIDE, SOUTH = WIDE, EAST = 1;
    /** What to add for a step in each direction. */
    static final int[] STEP = {-UP, UP, -SOUTH, SOUTH, -EAST, EAST};
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final int UNKNOWN = -1;

    private final BlockState[] states = new BlockState[WIDE * UP];
    private final int[] light = new int[WIDE * UP];
    private final int[] facts = new int[WIDE * UP];
    private final int[] numbers = new int[4096];
    private final BlockState[] kinds = new BlockState[256];
    private final int[] kindFacts = new int[256];
    private final DataLayer[] sky = new DataLayer[27], block = new DataLayer[27];
    @SuppressWarnings("unchecked") private final PalettedContainer<BlockState>[] sections = new PalettedContainer[27];
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private int x0, y0, z0;
    private boolean debug;
    RenderSectionRegion region;

    static int at(int x, int y, int z) { return (y + 2) * UP + (z + 2) * WIDE + x + 2; }

    /** False when there's nothing in the middle one. */
    boolean start(RenderSectionRegion region, SectionPos middle) {
        SectionCopy[] copies = ((RegionAccessor) region).vantix$sections();
        debug = ((SectionCopyAccessor) copies[13]).vantix$debug();
        for (int i = 0; i < 27; i++) sections[i] = ((SectionCopyAccessor) copies[i]).vantix$blocks();
        if (!debug && sections[13] == null) return false;
        this.region = region;
        x0 = middle.minBlockX() - 2;
        y0 = middle.minBlockY() - 2;
        z0 = middle.minBlockZ() - 2;
        Arrays.fill(states, null);
        Arrays.fill(facts, 0);
        if (!debug && !middle()) return false;
        Arrays.fill(light, UNKNOWN);
        var blocks = region.getLightEngine().getLayerListener(LightLayer.BLOCK);
        var skies = region.getLightEngine().getLayerListener(LightLayer.SKY);
        for (int z = 0, i = 0; z < 3; z++) for (int y = 0; y < 3; y++) for (int x = 0; x < 3; x++, i++) {
            SectionPos p = middle.offset(x - 1, y - 1, z - 1);
            block[i] = lit(blocks, p);
            sky[i] = lit(skies, p);
        }
        return true;
    }

    /** What's finished of the light, as the game may be writing the rest right now. */
    private static @Nullable DataLayer lit(LayerLightEventListener lights, SectionPos p) {
        return lights instanceof LightEngine<?, ?> e ? e.storage.getDataLayer(p.asLong(), true) : lights.getDataLayerData(p);
    }

    /** Takes all of the middle section out at once. False when it's nothing but air. */
    private boolean middle() {
        var in = Packed.of(sections[13]);
        var palette = in.vantix$palette();
        int count = palette.getSize();
        boolean few = count <= kinds.length;
        if (few) {
            int any = 0;
            for (int i = 0; i < count; i++) {
                BlockState s = palette.valueFor(i);
                kinds[i] = s;
                any |= (kindFacts[i] = Facts.of(s)) & ~Facts.EMPTY;
            }
            if (any == 0) return false;
        }
        in.vantix$storage().unpack(numbers);
        for (int y = 0, n = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
            for (int i = at(0, y, z), end = i + 16; i < end; i++, n++) {
                int k = numbers[n];
                if (few) {
                    states[i] = kinds[k];
                    facts[i] = kindFacts[k];
                } else facts[i] = Facts.of(states[i] = palette.valueFor(k));
            }
        }
        return true;
    }

    int facts(int i) {
        int f = facts[i];
        return f != 0 ? f : (facts[i] = Facts.of(state(i)));
    }

    void end() {
        region = null;
        Arrays.fill(sections, null);
        Arrays.fill(sky, null);
        Arrays.fill(block, null);
    }

    private static final int[] SECTION = new int[WIDE], IN = new int[WIDE];
    static {
        for (int i = 0; i < WIDE; i++) {
            SECTION[i] = i + 14 >> 4;
            IN[i] = i + 14 & 15;
        }
    }

    BlockState state(int i) {
        BlockState s = states[i];
        return s == null ? look(i) : s;
    }

    private BlockState look(int i) {
        int y = i / UP, z = i % UP / WIDE, x = i % WIDE;
        BlockState s;
        if (debug) s = region.getBlockState(pos.set(x0 + x, y0 + y, z0 + z));
        else {
            var in = sections[SECTION[x] + SECTION[y] * 3 + SECTION[z] * 9];
            s = in == null ? AIR : in.get(IN[x], IN[y], IN[z]);
        }
        return states[i] = s;
    }

    BlockPos pos(int i) { return pos.set(x0 + i % WIDE, y0 + i / UP, z0 + i % UP / WIDE); }

    /** How light it is there, without what the block does to it. */
    private int raw(int i) {
        int l = light[i];
        if (l != UNKNOWN) return l;
        int y = i / UP, z = i % UP / WIDE, x = i % WIDE, s = SECTION[x] + SECTION[y] * 3 + SECTION[z] * 9;
        DataLayer b = block[s], k = sky[s];
        int bl = b == null ? region.getBrightness(LightLayer.BLOCK, pos(i)) : b.get(IN[x], IN[y], IN[z]);
        int sk = k == null ? region.getBrightness(LightLayer.SKY, pos(i)) : k.get(IN[x], IN[y], IN[z]);
        return light[i] = bl << 4 | sk << 20;
    }

    private boolean glows(int i, int f) { return (f & Facts.EMISSIVE) != 0 || (f & Facts.ASK) != 0 && state(i).emissiveRendering(region, pos(i)); }

    int light(int i) {
        int f = facts(i);
        if (glows(i, f)) return LightTexture.FULL_BRIGHT;
        int l = raw(i), own = f >> Facts.GLOW & 15;
        return own > (l >> 4 & 15) ? l & 0xFF0000 | own << 4 : l;
    }

    /** The light there as if the block at another place was in it. */
    int light(int i, int block) {
        int f = facts(block);
        if (glows(block, f)) return LightTexture.FULL_BRIGHT;
        int l = raw(i), own = f >> Facts.GLOW & 15;
        return own > (l >> 4 & 15) ? l & 0xFF0000 | own << 4 : l;
    }

    float shade(int i) {
        int f = facts(i);
        return (f & Facts.STEADY) == 0 ? state(i).getShadeBrightness(region, pos(i)) : (f & Facts.DARK) != 0 ? .2f : 1;
    }

    /** Whether light goes past it into the corner behind. */
    boolean clear(int i) {
        int f = facts(i);
        if ((f & Facts.STEADY) != 0) return (f & Facts.CLEAR) != 0;
        BlockState s = state(i);
        return s.getLightBlock() == 0 || !s.isViewBlocking(region, pos(i));
    }
}
