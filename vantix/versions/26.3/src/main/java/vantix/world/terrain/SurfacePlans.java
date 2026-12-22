package vantix.world.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.MaterialSystem;
import net.minecraft.world.level.levelgen.material.condition.BiomeCondition;
import net.minecraft.world.level.levelgen.material.condition.ConditionEvaluator;
import net.minecraft.world.level.levelgen.material.condition.MaterialCondition;
import net.minecraft.world.level.levelgen.material.condition.NotCondition;
import net.minecraft.world.level.levelgen.material.condition.StoneDepthCondition;
import net.minecraft.world.level.levelgen.material.condition.VerticalGradientCondition;
import net.minecraft.world.level.levelgen.material.condition.YCondition;
import net.minecraft.world.level.levelgen.material.rule.BlockRule;
import net.minecraft.world.level.levelgen.material.rule.ConditionRule;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.material.rule.RuleEvaluator;
import net.minecraft.world.level.levelgen.material.rule.SequenceRule;
import net.minecraft.world.level.levelgen.placement.CaveSurface;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Reads the material rules of this version of the game. */
public final class SurfacePlans extends Plans {
    private final MaterialRule source;
    private final WorldGenerationContext world;

    private SurfacePlans(MaterialRule source, WorldGenerationContext world) {
        super(world.getMinGenY(), world.getGenDepth());
        this.source = source;
        this.world = world;
    }

    /** These plans, or new ones when the rules or the height of the world aren't the ones they were made for. */
    public static SurfacePlans of(SurfacePlans last, MaterialRule source, WorldGenerationContext world) {
        return last != null && last.source == source && last.minY == world.getMinGenY() && last.height == world.getGenDepth() ? last : new SurfacePlans(source, world);
    }

    @Override protected Node read(Holder<Biome> biome) { return read(source, biome); }

    private Node read(MaterialRule rule, Holder<Biome> biome) {
        return switch (rule) {
            case MaterialRule.HolderHolder h -> read(h.holder().value(), biome);
            case BlockRule b -> block(b.resultState());
            case ConditionRule c -> {
                int check = read(c.ifTrue(), biome);
                yield check == NEVER ? null : when(check, read(c.thenRun(), biome));
            }
            case SequenceRule s -> {
                List<Node> nodes = new ArrayList<>();
                for (MaterialRule r : s.sequence()) nodes.add(read(r, biome));
                yield row(nodes);
            }
            default -> rule(rule);
        };
    }

    private int read(MaterialCondition check, Holder<Biome> biome) {
        return switch (check) {
            case MaterialCondition.HolderHolder h -> read(h.holder().value(), biome);
            case NotCondition n -> not(read(n.target(), biome));
            case BiomeCondition b when b.biomes() instanceof HolderSet.Direct<Biome> set -> set.contains(biome) ? ALWAYS : NEVER;
            default -> check(check);
        };
    }

    @Override protected boolean isDepth(Object check) { return check instanceof StoneDepthCondition; }

    @Override
    protected int atHeight(Object check, int y) {
        if (check instanceof VerticalGradientCondition g)
            return y <= g.trueAtAndBelow().resolveY(world) ? 1 : y >= g.falseAtAndAbove().resolveY(world) ? 0 : -1;
        if (check instanceof YCondition c && c.surfaceDepthMultiplier() == 0 && !c.addStoneDepth()) return y >= c.anchor().resolveY(world) ? 1 : 0;
        return -1;
    }

    public void build(MaterialSystem system, RandomState random, BiomeManager biomes, WorldGenerationContext world, ChunkAccess chunk, NoiseChunk noise, Set<Holder<Biome>> possible) {
        BiomeCells cells = new BiomeCells(biomes, biomes.noiseBiomeSource::getNoiseBiome, biomes.biomeZoomSeed, chunk.getPos().getMinBlockX(), chunk.getMinY(), chunk.getPos().getMinBlockZ(), chunk.getHeight());
        DensityVolume all = noise.volume();
        int top = chunk.getSectionYFromSectionIndex(chunk.getHighestFilledSectionIndex()) * 16 + 15;
        DensityVolume filled = new DensityVolume(all.sizeX(), Math.max(top - all.minBlockY() + 1, 1), all.sizeZ(), all.minBlockX(), all.minBlockY(), all.minBlockZ());
        MaterialRuleContext context = new MaterialRuleContext(system, random, filled, noise.cachingSamplers(), p -> cells.at(p.getX(), p.getY(), p.getZ()), world, possible);
        new Build(this, system, context, chunk, cells).run(false);
    }

    private static final class Build extends SurfaceBuild {
        private final SurfacePlans plans;
        private final MaterialSystem system;
        private final MaterialRuleContext context;
        private ConditionEvaluator[] checks;
        private RuleEvaluator[] rules;

        Build(SurfacePlans plans, MaterialSystem system, MaterialRuleContext context, ChunkAccess chunk, BiomeCells biomes) {
            super(plans, chunk, biomes);
            this.plans = plans;
            this.system = system;
            this.context = context;
            checks = new ConditionEvaluator[plans.checks.length];
            rules = new RuleEvaluator[plans.rules.length];
        }

        @Override
        protected boolean check(int i) {
            ConditionEvaluator c = i < checks.length ? checks[i] : null;
            return (c != null ? c : first(i)).test();
        }

        private ConditionEvaluator first(int i) {
            if (i >= checks.length) checks = java.util.Arrays.copyOf(checks, plans.checks.length);
            return checks[i] = ((MaterialCondition) plans.checks[i]).compile(context);
        }

        @Override
        protected BlockState rule(int i, int x, int y, int z) {
            if (i >= rules.length) rules = java.util.Arrays.copyOf(rules, plans.rules.length);
            if (rules[i] == null) rules[i] = ((MaterialRule) plans.rules[i]).compile(context);
            return rules[i].tryApply(x, y, z);
        }

        @Override
        protected int limit(int i) {
            StoneDepthCondition c = (StoneDepthCondition) plans.checks[i];
            return 1 + c.offset() + (c.addSurfaceDepth() ? context.surfaceDepth() : 0)
                    + (c.secondaryDepthRange() == 0 ? 0 : (int) Mth.map(context.getSurfaceSecondary(), -1.0, 1.0, 0.0, (double) c.secondaryDepthRange()));
        }

        @Override protected boolean ceiling(int i) { return ((StoneDepthCondition) plans.checks[i]).surfaceType() == CaveSurface.CEILING; }

        @Override
        protected void column(int x, int z) {
            context.updateXZ(x, z, MaterialSystem.getSurfaceGradientX(chunk, x & 15, z & 15), MaterialSystem.getSurfaceGradientZ(chunk, x & 15, z & 15));
        }

        @Override protected void block(int above, int below, int water, int x, int y, int z) { context.updateY(above, below, water, y); }

        @Override protected boolean covers(BlockState state) { return true; }

        @Override protected void badlands(int x, int z, int top) { system.erodedBadlandsExtension(this, x, z, top, chunk); }

        @Override
        protected void icebergs(Holder<Biome> biome, int x, int z, int top) {
            system.frozenOceanExtension(context.getMinSurfaceLevel(), biome.value(), this, new BlockPos.MutableBlockPos(), x, z, top);
        }

        @Override protected void marked(BlockPos pos) { chunk.markPosForPostProcessing(pos); }
    }
}
