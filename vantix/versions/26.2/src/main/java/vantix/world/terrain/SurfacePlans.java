package vantix.world.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.SurfaceSystem;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.placement.CaveSurface;

import java.util.ArrayList;
import java.util.List;

/** Reads the surface rules of this version of the game. */
public final class SurfacePlans extends Plans {
    private final SurfaceRules.RuleSource source;
    private final WorldGenerationContext world;

    private SurfacePlans(SurfaceRules.RuleSource source, WorldGenerationContext world) {
        super(world.getMinGenY(), world.getGenDepth());
        this.source = source;
        this.world = world;
    }

    /** These plans, or new ones when the rules or the height of the world aren't the ones they were made for. */
    public static SurfacePlans of(SurfacePlans last, SurfaceRules.RuleSource source, WorldGenerationContext world) {
        return last != null && last.source == source && last.minY == world.getMinGenY() && last.height == world.getGenDepth() ? last : new SurfacePlans(source, world);
    }

    @Override protected Node read(Holder<Biome> biome) { return read(source, biome); }

    private Node read(SurfaceRules.RuleSource rule, Holder<Biome> biome) {
        if (rule instanceof SurfaceRules.BlockRuleSource b) return block(b.resultState());
        if (rule instanceof SurfaceRules.TestRuleSource t) {
            int check = read(t.ifTrue(), biome);
            return check == NEVER ? null : when(check, read(t.thenRun(), biome));
        }
        if (rule instanceof SurfaceRules.SequenceRuleSource s) {
            List<Node> nodes = new ArrayList<>();
            for (SurfaceRules.RuleSource r : s.sequence()) nodes.add(read(r, biome));
            return row(nodes);
        }
        return rule(rule);
    }

    private int read(SurfaceRules.ConditionSource check, Holder<Biome> biome) {
        if (check instanceof SurfaceRules.NotConditionSource n) return not(read(n.target(), biome));
        if (check instanceof SurfaceRules.BiomeConditionSource b && b.biomes() instanceof HolderSet.Direct<Biome> set) return set.contains(biome) ? ALWAYS : NEVER;
        return check(check);
    }

    @Override protected boolean isDepth(Object check) { return check instanceof SurfaceRules.StoneDepthCheck; }

    @Override
    protected int atHeight(Object check, int y) {
        if (check instanceof SurfaceRules.VerticalGradientConditionSource g)
            return y <= g.trueAtAndBelow().resolveY(world) ? 1 : y >= g.falseAtAndAbove().resolveY(world) ? 0 : -1;
        if (check instanceof SurfaceRules.YConditionSource c && c.surfaceDepthMultiplier() == 0 && !c.addStoneDepth())
            return y >= c.anchor().resolveY(world) ? 1 : 0;
        return -1;
    }

    public void build(SurfaceSystem system, RandomState random, BiomeManager biomes, boolean flat, WorldGenerationContext world, ChunkAccess chunk, NoiseChunk noise, java.util.Set<Holder<Biome>> possible) {
        BiomeCells cells = new BiomeCells(biomes, biomes.noiseBiomeSource::getNoiseBiome, biomes.biomeZoomSeed, chunk.getPos().getMinBlockX(), chunk.getMinY(), chunk.getPos().getMinBlockZ(), chunk.getHeight());
        SurfaceRules.Context context = new SurfaceRules.Context(system, random, chunk, noise, p -> cells.at(p.getX(), p.getY(), p.getZ()), world, possible);
        new Build(this, system, context, chunk, cells).run(flat);
    }

    private static final class Build extends SurfaceBuild {
        private final SurfacePlans plans;
        private final SurfaceSystem system;
        private final SurfaceRules.Context context;
        private SurfaceRules.Condition[] checks;
        private SurfaceRules.SurfaceRule[] rules;

        Build(SurfacePlans plans, SurfaceSystem system, SurfaceRules.Context context, ChunkAccess chunk, BiomeCells biomes) {
            super(plans, chunk, biomes);
            this.plans = plans;
            this.system = system;
            this.context = context;
            checks = new SurfaceRules.Condition[plans.checks.length];
            rules = new SurfaceRules.SurfaceRule[plans.rules.length];
        }

        @Override
        protected boolean check(int i) {
            SurfaceRules.Condition c = i < checks.length ? checks[i] : null;
            return (c != null ? c : first(i)).test();
        }

        private SurfaceRules.Condition first(int i) {
            if (i >= checks.length) checks = java.util.Arrays.copyOf(checks, plans.checks.length);
            return checks[i] = ((SurfaceRules.ConditionSource) plans.checks[i]).apply(context);
        }

        @Override
        protected BlockState rule(int i, int x, int y, int z) {
            if (i >= rules.length) rules = java.util.Arrays.copyOf(rules, plans.rules.length);
            if (rules[i] == null) rules[i] = ((SurfaceRules.RuleSource) plans.rules[i]).apply(context);
            return rules[i].tryApply(x, y, z);
        }

        @Override
        protected int limit(int i) {
            SurfaceRules.StoneDepthCheck c = (SurfaceRules.StoneDepthCheck) plans.checks[i];
            return 1 + c.offset() + (c.addSurfaceDepth() ? context.surfaceDepth : 0)
                    + (c.secondaryDepthRange() == 0 ? 0 : (int) Mth.map(context.getSurfaceSecondary(), -1.0, 1.0, 0.0, (double) c.secondaryDepthRange()));
        }

        @Override protected boolean ceiling(int i) { return ((SurfaceRules.StoneDepthCheck) plans.checks[i]).surfaceType() == CaveSurface.CEILING; }

        @Override protected void column(int x, int z) { context.updateXZ(x, z); }

        @Override protected void block(int above, int below, int water, int x, int y, int z) { context.updateY(above, below, water, y); }

        @Override protected boolean covers(BlockState state) { return state == system.defaultBlock; }

        @Override protected void badlands(int x, int z, int top) { system.erodedBadlandsExtension(this, x, z, top, chunk); }

        @Override
        protected void icebergs(Holder<Biome> biome, int x, int z, int top) {
            system.frozenOceanExtension(context.getMinSurfaceLevel(), biome.value(), this, new BlockPos.MutableBlockPos(), x, z, top);
        }

        @Override protected void marked(BlockPos pos) { chunk.markPosForPostProcessing(pos); }
    }
}
