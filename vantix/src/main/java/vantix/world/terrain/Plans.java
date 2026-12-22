package vantix.world.terrain;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A dimension's surface rules, made shorter for each biome. The game walks through the rules of every biome for every
 * block. Here a biome gets a plan with only the rules it can ever use. A second, even shorter plan is for blocks deep
 * inside the ground, and most of its answers depend only on the height, so those are worked out once and kept.
 */
public abstract class Plans {
    protected static final int NEVER = -2, ALWAYS = -1;

    /** A step of a plan. A check is its number times two, plus one when it's the other way round. */
    protected abstract static sealed class Node {
        abstract BlockState at(SurfaceBuild b, int x, int y, int z);
    }

    private static final class Block extends Node {
        final BlockState state;

        Block(BlockState state) { this.state = state; }

        @Override BlockState at(SurfaceBuild b, int x, int y, int z) { return state; }
    }

    private static final class Rule extends Node {
        final int rule;

        Rule(int rule) { this.rule = rule; }

        @Override BlockState at(SurfaceBuild b, int x, int y, int z) { return b.rule(rule, x, y, z); }
    }

    private static final class Check extends Node {
        final int check;
        final Node then;

        Check(int check, Node then) { this.check = check; this.then = then; }

        @Override BlockState at(SurfaceBuild b, int x, int y, int z) {
            return b.check(check >> 1) == ((check & 1) == 0) ? then.at(b, x, y, z) : null;
        }
    }

    private static final class Row extends Node {
        final Node[] nodes;

        Row(Node[] nodes) { this.nodes = nodes; }

        @Override BlockState at(SurfaceBuild b, int x, int y, int z) {
            for (Node n : nodes) {
                BlockState s = n.at(b, x, y, z);
                if (s != null) return s;
            }
            return null;
        }
    }

    static final Node NOTHING = new Row(new Node[0]);

    /** The rules of one biome, with what is left of them at each height: everywhere, and deep in the ground. */
    public static final class Plan {
        final Node[] all, deep;
        /** All the rules, for a block above or below the heights the dimension is made for. */
        final Node outside;
        /** The checks for how deep a block is in the ground. */
        final int[] depths;

        Plan(Node outside, Node[] all, Node[] deep, int[] depths) {
            this.outside = outside;
            this.all = all;
            this.deep = deep;
            this.depths = depths;
        }
    }

    /** The block a step always gives; null when it gives none or depends on more. */
    static BlockState always(Node n) { return n instanceof Block b ? b.state : null; }

    protected final int minY, height;
    private final Map<Object, Integer> known = new HashMap<>();
    protected volatile Object[] checks = {}, rules = {};
    private final Map<Holder<Biome>, Plan> plans = new ConcurrentHashMap<>();

    protected Plans(int minY, int height) {
        this.minY = minY;
        this.height = height;
    }

    /** The steps for a rule of the game in this biome, or null when it can never place anything. */
    protected abstract Node read(Holder<Biome> biome);

    /** Whether this check is about how deep a block is below or above the next open space. */
    protected abstract boolean isDepth(Object check);

    /** The check's answer at a height when nothing else matters: 1 yes, 0 no, -1 it depends. */
    protected abstract int atHeight(Object check, int y);

    final Plan plan(Holder<Biome> biome) {
        Plan p = plans.get(biome);
        return p != null ? p : make(biome);
    }

    private synchronized Plan make(Holder<Biome> biome) {
        Plan p = plans.get(biome);
        if (p != null) return p;
        Node all = or(read(biome)), deep = or(deepen(all));
        List<Integer> depths = new ArrayList<>();
        depths(all, depths);
        Node[] alls = new Node[height], deeps = new Node[height];
        for (int i = 0; i < height; i++) {
            alls[i] = or(at(all, minY + i));
            deeps[i] = or(at(deep, minY + i));
        }
        p = new Plan(all, alls, deeps, depths.stream().distinct().mapToInt(Integer::intValue).toArray());
        plans.put(biome, p);
        return p;
    }

    private static Node or(Node n) { return n == null ? NOTHING : n; }

    protected final Node block(BlockState state) { return new Block(state); }

    protected final Node rule(Object rule) {
        for (int i = 0; i < rules.length; i++) if (rules[i] == rule) return new Rule(i);
        Object[] more = Arrays.copyOf(rules, rules.length + 1);
        more[rules.length] = rule;
        rules = more;
        return new Rule(more.length - 1);
    }

    /** The number of a check of the game; equal checks share one, and with it the answer. */
    protected final int check(Object check) {
        Integer i = known.get(check);
        if (i == null) {
            Object[] more = Arrays.copyOf(checks, checks.length + 1);
            more[checks.length] = check;
            known.put(check, i = checks.length);
            checks = more;
        }
        return i * 2;
    }

    protected static int not(int check) { return check == NEVER ? ALWAYS : check == ALWAYS ? NEVER : check ^ 1; }

    protected static Node when(int check, Node then) {
        return check == NEVER || then == null ? null : check == ALWAYS ? then : new Check(check, then);
    }

    protected static Node row(List<Node> nodes) {
        List<Node> out = new ArrayList<>();
        for (Node n : nodes) {
            if (n instanceof Row r) out.addAll(Arrays.asList(r.nodes));
            else if (n != null) out.add(n);
            // nothing after a plain block is ever reached
            if (!out.isEmpty() && out.getLast() instanceof Block) break;
        }
        return out.isEmpty() ? null : out.size() == 1 ? out.getFirst() : new Row(out.toArray(new Node[0]));
    }

    private Node deepen(Node n) {
        return switch (n) {
            case Check c -> {
                int check = isDepth(checks[c.check >> 1]) ? (c.check & 1) == 0 ? NEVER : ALWAYS : c.check;
                yield check == NEVER ? null : when(check, deepen(c.then));
            }
            case Row r -> {
                List<Node> l = new ArrayList<>();
                for (Node x : r.nodes) l.add(deepen(x));
                yield row(l);
            }
            default -> n;
        };
    }

    private void depths(Node n, List<Integer> out) {
        if (n instanceof Check c) {
            if (isDepth(checks[c.check >> 1])) out.add(c.check >> 1);
            depths(c.then, out);
        } else if (n instanceof Row r) for (Node x : r.nodes) depths(x, out);
    }

    /** What is left of a plan at one height. */
    private Node at(Node n, int y) {
        return switch (n) {
            case Check c -> {
                int a = atHeight(checks[c.check >> 1], y), check = a < 0 ? c.check : (a == 1) == ((c.check & 1) == 0) ? ALWAYS : NEVER;
                yield check == NEVER ? null : when(check, at(c.then, y));
            }
            case Row r -> {
                List<Node> l = new ArrayList<>();
                for (Node x : r.nodes) l.add(at(x, y));
                yield row(l);
            }
            default -> n;
        };
    }
}
