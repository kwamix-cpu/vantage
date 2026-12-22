package vantix.ctm;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The rules that can count for a block in one of its states, sorted out by the textures it has as they're met. */
public final class Look {
    final Rules rules;
    private final Rule[] any;
    /** A glass pane, that has faces where it touches the one above. */
    final boolean pane;
    private volatile Slice[] slices = {};

    /** What there is to do for one texture. */
    static final class Slice {
        final TextureAtlasSprite of, glow;
        /** For the texture the block has itself, and for one that a rule put there. */
        final Rule[] rules, later;
        final boolean nothing;

        private Slice(TextureAtlasSprite of, Look look) {
            this.of = of;
            glow = look.rules.glow(of);
            List<Rule> rules = new ArrayList<>(), later = new ArrayList<>();
            for (Rule r : look.any) {
                boolean named = r.forTiles != null;
                if (named && !r.forTiles.contains(of.contents().name())) continue;
                rules.add(r);
                if (named) later.add(r);
            }
            this.rules = rules.toArray(Rule[]::new);
            this.later = later.toArray(Rule[]::new);
            nothing = glow == null && rules.isEmpty();
        }
    }

    private Look(Rules rules, Rule[] any, boolean pane) {
        this.pane = pane;
        this.rules = rules;
        this.any = any;
    }

    /** Null when nothing can ever change for that state. */
    public static Look of(Rules rules, BlockState state) {
        if (state.isAir() || Rules.ELSEWHERE) return null;
        boolean pane = state.is(Blocks.GLASS_PANE) || state.getBlock() instanceof StainedGlassPaneBlock;
        Rule[] any = Arrays.stream(rules.all).filter(r -> r.isFor(state)).toArray(Rule[]::new);
        return any.length == 0 && rules.glow == null && !pane ? null : new Look(rules, any, pane);
    }

    Slice slice(TextureAtlasSprite of) {
        for (Slice s : slices) if (s.of == of) return s;
        return add(of);
    }

    private synchronized Slice add(TextureAtlasSprite of) {
        for (Slice s : slices) if (s.of == of) return s;
        Slice made = new Slice(of, this);
        Slice[] more = Arrays.copyOf(slices, slices.length + 1);
        more[slices.length] = made;
        slices = more;
        return made;
    }
}
