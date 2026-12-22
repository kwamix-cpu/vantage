package vantix.ctm;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import vantix.config.Prefs;

import java.util.Set;

/** Picks the tile for each side of a block from what's around it. Each thread that builds chunks has its own. */
public final class Joiner {
    /** Where the bits of a mask of joined neighbours start: left, and from there round the bottom, two to a side. */
    private static final int LEFT = 0, DOWN = 2, RIGHT = 4, UP = 6;

    /** The tile of the 47 for each mask, with corners only where both sides next to them join. */
    private static final byte[] TILES = new byte[256];
    static {
        int[][] known = {{0, 0}, {1, 3}, {4, 12}, {5, 5}, {7, 15}, {16, 1}, {17, 2}, {20, 4}, {21, 7}, {23, 29}, {28, 13}, {29, 31}, {31, 14}, {64, 36}, {65, 17}, {68, 24}, {69, 19}, {71, 43}, {80, 16}, {81, 18}, {84, 6}, {85, 46}, {87, 21}, {92, 28}, {93, 9}, {95, 22}, {112, 37}, {113, 40}, {116, 30}, {117, 8}, {119, 34}, {124, 25}, {125, 23}, {127, 45}, {193, 39}, {197, 41}, {199, 27}, {209, 42}, {213, 20}, {215, 10}, {221, 35}, {223, 44}, {241, 38}, {245, 11}, {247, 32}, {253, 33}, {255, 26}};
        for (int[] k : known) TILES[k[0]] = (byte) k[1];
    }
    /** The overlay tiles that cover sides that touch, by mask with the bits of the sides only, and those of one corner. */
    private static final int[] EDGES = new int[16], CORNERS = {2, 0, 14, 16};
    static {
        int[][] known = {{1, 9}, {2, 1}, {4, 7}, {8, 15}, {3, 4}, {6, 3}, {12, 10}, {9, 11}, {7, 5}, {11, 6}, {14, 12}, {13, 13}, {15, 8}};
        for (int[] k : known) EDGES[k[0]] = k[1];
    }

    static int mask(int tile) {
        for (int i = 0; i < 256; i++) if (TILES[i] == tile && (i != 0 || tile == 0)) return i;
        return 0;
    }

    private Look look;
    private BlockGetter level;
    private BlockPos pos;
    private BlockState state;
    private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(), front = new BlockPos.MutableBlockPos();
    /** Left, down, right and up on the tile, in the world. */
    private final Direction[] turned = new Direction[4], drawn = new Direction[4];

    public void start(Look look, BlockGetter level, BlockPos pos, BlockState state) {
        this.look = look;
        this.level = level;
        this.pos = pos;
        this.state = state;
    }

    /** Gives a face its tile. False when it's been replaced by others. */
    public boolean join(Face f, boolean connect, boolean glow) {
        if (look.pane && f.side().getAxis() == Direction.Axis.Y && Prefs.World.PANES.on() && between(f)) return false;
        TextureAtlasSprite now = f.sprite();
        Look.Slice slice = look.slice(now);
        if (slice.nothing) return true;
        if (connect) {
            Rule used = null, used2 = null, used3 = null;
            for (int pass = 0; pass < 4; pass++) {
                TextureAtlasSprite next = null;
                for (Rule rule : pass == 0 ? slice.rules : slice.later) {
                    if (rule == used || rule == used2 || rule == used3 || !rule.here(level, pos, f.side())) continue;
                    if (rule.over) {
                        over(rule, f, now, glow);
                        continue;
                    }
                    if (rule.method == Method.COMPACT) {
                        if (compact(rule, f, now, glow)) return false;
                        // it was one tile after all
                        next = one;
                    } else next = rule.sprite(pick(rule, f, now), now);
                    if (next == null) continue;
                    used3 = used2;
                    used2 = used;
                    used = rule;
                    break;
                }
                if (next == null || next == now) break;
                replace(f, now, next);
                now = next;
                slice = look.slice(now);
            }
        }
        if (glow && slice.glow != null) glow(f, now, slice.glow);
        return true;
    }

    /** Whether that's the top or bottom of a part of a glass pane that goes on in the one above or below. */
    private boolean between(Face f) {
        BlockState other = level.getBlockState(at.setWithOffset(pos, f.side()));
        if (!other.is(state.getBlock())) return false;
        float x = (f.x(0) + f.x(1) + f.x(2) + f.x(3)) / 4 - .5f, z = (f.z(0) + f.z(1) + f.z(2) + f.z(3)) / 4 - .5f, y = f.y(0);
        if (f.side() == Direction.UP ? y < .99f : y > .01f) return false;
        if (Math.abs(x) < .1f && Math.abs(z) < .1f) return true;
        return other.getValue(Math.abs(x) > Math.abs(z) ? x > 0 ? BlockStateProperties.EAST : BlockStateProperties.WEST : z > 0 ? BlockStateProperties.SOUTH : BlockStateProperties.NORTH);
    }

    private static void replace(Face f, TextureAtlasSprite from, TextureAtlasSprite to) {
        move(f, from, to);
        f.changed(to);
    }

    private static void move(Face f, TextureAtlasSprite from, TextureAtlasSprite to) {
        float u = from.getU0(), v = from.getV0(), w = (to.getU1() - to.getU0()) / (from.getU1() - u), h = (to.getV1() - to.getV0()) / (from.getV1() - v);
        for (int i = 0; i < 4; i++) f.uv(i, to.getU0() + (f.u(i) - u) * w, to.getV0() + (f.v(i) - v) * h);
    }

    private static void glow(Face f, TextureAtlasSprite now, TextureAtlasSprite glow) {
        Face lit = f.copy();
        replace(lit, now, glow);
        lit.glow();
        lit.done();
    }

    /** The number of the tile, or -1 for none. */
    private int pick(Rule rule, Face f, TextureAtlasSprite now) {
        Direction side = f.side();
        return switch (rule.method) {
            case FIXED -> 0;
            case CTM -> {
                turn(rule, f);
                yield TILES[corners(rule, f, now)];
            }
            case HORIZONTAL -> {
                turn(rule, f);
                yield row(joins(rule, f, now, LEFT), joins(rule, f, now, RIGHT));
            }
            case VERTICAL -> {
                turn(rule, f);
                yield row(joins(rule, f, now, DOWN), joins(rule, f, now, UP));
            }
            case HORIZONTAL_VERTICAL -> {
                turn(rule, f);
                yield both(rule, f, now, LEFT, UP, RIGHT, DOWN);
            }
            case VERTICAL_HORIZONTAL -> {
                turn(rule, f);
                yield both(rule, f, now, DOWN, RIGHT, UP, LEFT);
            }
            case TOP -> {
                Direction.Axis along = state.hasProperty(BlockStateProperties.AXIS) ? state.getValue(BlockStateProperties.AXIS) : Direction.Axis.Y;
                if (side.getAxis() == along) yield -1;
                Direction up = Direction.fromAxisAndDirection(along, Direction.AxisDirection.POSITIVE);
                yield joins(rule, f, now, up, null) ? 0 : -1;
            }
            case RANDOM -> random(rule, side);
            case REPEAT -> {
                if (rule.turn != Rule.Turn.NONE) turn(rule, f);
                else still(same(rule, side), turned);
                yield Math.floorMod(along(turned[2]), rule.width) + Math.floorMod(along(turned[1]), rule.height) * rule.width;
            }
            default -> -1;
        };
    }

    /** Four tiles: a start, a middle, an end, and one that's alone. */
    private static int row(boolean before, boolean after) { return before ? after ? 1 : 2 : after ? 0 : 3; }

    /** First along one way; blocks alone in that join the other way with others that are alone too. */
    private int both(Rule rule, Face f, TextureAtlasSprite now, int before, int up, int after, int down) {
        int row = row(joins(rule, f, now, before), joins(rule, f, now, after));
        if (row != 3) return row;
        boolean above = alone(rule, f, now, up), below = alone(rule, f, now, down);
        return above ? below ? 5 : 4 : below ? 6 : 3;
    }

    private boolean alone(Rule rule, Face f, TextureAtlasSprite now, int way) {
        return joins(rule, f, now, way) && !joins(rule, f, now, way + 1 & 7) && !joins(rule, f, now, way + 7 & 7);
    }

    /** All that join, with corners only where both sides next to them do. */
    private int corners(Rule rule, Face f, TextureAtlasSprite now) {
        int mask = 0;
        for (int i = 0; i < 8; i += 2) if (joins(rule, f, now, i)) mask |= 1 << i;
        for (int i = 1; i < 8; i += 2) if ((mask >> i - 1 & 1) != 0 && (mask >> (i + 1 & 7) & 1) != 0 && joins(rule, f, now, i)) mask |= 1 << i;
        return mask;
    }

    /** One of eight ways round the tile. */
    private boolean joins(Rule rule, Face f, TextureAtlasSprite now, int way) {
        return joins(rule, f, now, turned[way >> 1], (way & 1) == 0 ? null : turned[(way >> 1) + 1 & 3]);
    }

    private boolean joins(Rule rule, Face f, TextureAtlasSprite now, Direction a, Direction b) {
        at.setWithOffset(pos, a);
        if (b != null) at.move(b);
        if (!like(rule, f, now)) return false;
        // around an inside corner the edge stays
        if (!rule.innerSeams) return true;
        at.move(f.side());
        return !like(rule, f, now);
    }

    /** Whether what's at {@link #at} is the same as this, in the way the rule asks. */
    private boolean like(Rule rule, Face f, TextureAtlasSprite now) {
        BlockState other = f.seen(level.getBlockState(at), at, f.side(), state, pos);
        return switch (rule.connect) {
            case BLOCK -> other.is(state.getBlock());
            case STATE -> other == state;
            case TILE -> !other.isAir() && look.rules.side(other, f.side()) == now;
        };
    }

    private static Direction same(Rule rule, Direction side) {
        if (rule.same == 1) return side;
        if (rule.same == 6) return Direction.DOWN;
        return switch (side) { case UP -> Direction.DOWN; case SOUTH -> Direction.NORTH; case EAST -> Direction.WEST; default -> side; };
    }

    /** How far along a direction this block is. */
    private int along(Direction d) {
        return switch (d) {
            case EAST -> pos.getX();
            case WEST -> -pos.getX() - 1;
            case SOUTH -> pos.getZ();
            case NORTH -> -pos.getZ() - 1;
            case DOWN -> -pos.getY();
            case UP -> pos.getY() - 1;
        };
    }

    private int random(Rule rule, Direction side) {
        int y = pos.getY();
        // both halves of a door or a tall plant get the same
        if (rule.linked && state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) y--;
        long n = mix(mix(mix(same(rule, side).ordinal() + 1L ^ pos.getX() * 0x9E3779B97F4A7C15L) ^ y * 0xC2B2AE3D27D4EB4FL) ^ pos.getZ() * 0x165667B19E3779F9L);
        for (int i = 0; i < rule.loops; i++) n = mix(n);
        int r = (int) (n >>> 33);
        if (rule.total == 0) return r % rule.tiles.size();
        r %= rule.total;
        int i = 0;
        while ((r -= rule.weights[i]) >= 0) i++;
        return i;
    }

    private static long mix(long n) {
        n = (n ^ n >>> 30) * 0xBF58476D1CE4E5B9L;
        n = (n ^ n >>> 27) * 0x94D049BB133111EBL;
        return n ^ n >>> 31;
    }

    // which way the tile is turned

    private void turn(Rule rule, Face f) {
        switch (rule.turn) {
            case NONE -> still(f.side(), turned);
            case TEXTURE -> texture(f, turned);
            case STATE_AXIS -> log(f.side(), state.hasProperty(BlockStateProperties.AXIS) ? state.getValue(BlockStateProperties.AXIS) : Direction.Axis.Y);
        }
    }

    private static void set(Direction[] to, Direction right, Direction down) {
        to[0] = right.getOpposite();
        to[1] = down;
        to[2] = right;
        to[3] = down.getOpposite();
    }

    /** As a full block that isn't turned has its texture. */
    private static void still(Direction side, Direction[] to) {
        switch (side) {
            case DOWN -> set(to, Direction.EAST, Direction.NORTH);
            case UP -> set(to, Direction.EAST, Direction.SOUTH);
            default -> set(to, side.getCounterClockWise(), Direction.DOWN);
        }
    }

    /** Turned with a log on its side. */
    private void log(Direction side, Direction.Axis axis) {
        switch (axis) {
            case Y -> still(side, turned);
            case X -> {
                switch (side) {
                    case DOWN -> set(turned, Direction.NORTH, Direction.WEST);
                    case UP -> set(turned, Direction.SOUTH, Direction.WEST);
                    case NORTH -> set(turned, Direction.UP, Direction.WEST);
                    case SOUTH -> set(turned, Direction.DOWN, Direction.WEST);
                    case EAST -> set(turned, Direction.SOUTH, Direction.UP);
                    case WEST -> set(turned, Direction.SOUTH, Direction.DOWN);
                }
            }
            case Z -> {
                switch (side) {
                    case DOWN -> set(turned, Direction.WEST, Direction.SOUTH);
                    case UP -> set(turned, Direction.EAST, Direction.SOUTH);
                    case NORTH -> set(turned, Direction.EAST, Direction.UP);
                    case SOUTH -> set(turned, Direction.EAST, Direction.DOWN);
                    case EAST -> set(turned, Direction.DOWN, Direction.SOUTH);
                    case WEST -> set(turned, Direction.UP, Direction.SOUTH);
                }
            }
        }
    }

    /** The way the texture lies on this face, from its corners. */
    private static void texture(Face f, Direction[] to) {
        Direction side = f.side();
        float u = f.u(0) + f.u(1) + f.u(2) + f.u(3), v = f.v(0) + f.v(1) + f.v(2) + f.v(3);
        float ux = 0, uy = 0, uz = 0, vx = 0, vy = 0, vz = 0;
        for (int i = 0; i < 4; i++) {
            // four times how far it is from the middle
            float du = f.u(i) * 4 - u, dv = f.v(i) * 4 - v;
            ux += du * f.x(i);
            uy += du * f.y(i);
            uz += du * f.z(i);
            vx += dv * f.x(i);
            vy += dv * f.y(i);
            vz += dv * f.z(i);
        }
        Direction right = main(side, ux, uy, uz), down = main(side, vx, vy, vz);
        if (right.getAxis() == down.getAxis()) still(side, to);
        else set(to, right, down);
    }

    /** The direction along the face that's most of it. */
    private static Direction main(Direction side, float x, float y, float z) {
        switch (side.getAxis()) {
            case X -> x = 0;
            case Y -> y = 0;
            case Z -> z = 0;
        }
        float ax = Math.abs(x), ay = Math.abs(y), az = Math.abs(z);
        if (ay >= ax && ay >= az && side.getAxis() != Direction.Axis.Y) return y > 0 ? Direction.UP : Direction.DOWN;
        if (ax >= az && side.getAxis() != Direction.Axis.X) return x > 0 ? Direction.EAST : Direction.WEST;
        return z > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    // the five tiles that quarters of others are made of

    private final int[] quarters = new int[4];
    private TextureAtlasSprite one;

    /** Cuts the face up and adds the parts. False when it's all one tile, which is then in {@link #one}, or null for none. */
    private boolean compact(Rule rule, Face f, TextureAtlasSprite now, boolean glow) {
        turn(rule, f);
        one = null;
        if (rule.whole != null) {
            int tile = rule.whole[TILES[corners(rule, f, now)]];
            if (tile >= 0) {
                one = rule.sprite(tile, now);
                return false;
            }
        }
        texture(f, drawn);
        // top left, top right, bottom left and bottom right of the texture
        for (int i = 0; i < 4; i++) {
            Direction a = drawn[(i & 1) == 0 ? 0 : 2], b = drawn[(i & 2) == 0 ? 3 : 1];
            boolean ja = joins(rule, f, now, a, null), jb = joins(rule, f, now, b, null);
            quarters[i] = ja && jb ? joins(rule, f, now, a, b) ? 1 : 4 : !ja && !jb ? 0 : (ja ? a : b).getAxis() == turned[0].getAxis() ? 3 : 2;
        }
        int[] q = quarters;
        if (q[0] == q[1] && q[2] == q[3] && q[0] == q[2]) {
            one = rule.sprite(q[0], now);
            return false;
        }
        if (q[0] == q[2] || q[1] == q[3]) {
            for (int i = 0; i < 2; i++) {
                float u = i / 2f;
                if (q[i] == q[i + 2]) part(rule, f, now, q[i], u, 0, u + .5f, 1, glow);
                else {
                    part(rule, f, now, q[i], u, 0, u + .5f, .5f, glow);
                    part(rule, f, now, q[i + 2], u, .5f, u + .5f, 1, glow);
                }
            }
            return true;
        }
        for (int i = 0; i < 4; i += 2) {
            float v = i / 4f;
            if (q[i] == q[i + 1]) part(rule, f, now, q[i], 0, v, 1, v + .5f, glow);
            else {
                part(rule, f, now, q[i], 0, v, .5f, v + .5f, glow);
                part(rule, f, now, q[i + 1], .5f, v, 1, v + .5f, glow);
            }
        }
        return true;
    }

    /** What the face has of one part of its texture, with another tile there. */
    private void part(Rule rule, Face f, TextureAtlasSprite now, int tile, float u0, float v0, float u1, float v1, boolean glow) {
        float w = now.getU1() - now.getU0(), h = now.getV1() - now.getV0();
        u0 = now.getU0() + u0 * w;
        u1 = now.getU0() + u1 * w;
        v0 = now.getV0() + v0 * h;
        v1 = now.getV0() + v1 * h;
        // where the texture's directions go on the face
        float lu = Float.MAX_VALUE, hu = -Float.MAX_VALUE, lv = lu, hv = hu;
        for (int i = 0; i < 4; i++) {
            lu = Math.min(lu, f.u(i));
            hu = Math.max(hu, f.u(i));
            lv = Math.min(lv, f.v(i));
            hv = Math.max(hv, f.v(i));
        }
        float tiny = w * 1e-4f;
        if (Math.min(u1, hu) - Math.max(u0, lu) < tiny || Math.min(v1, hv) - Math.max(v0, lv) < tiny) return;
        Face out = f.copy();
        for (int i = 0; i < 4; i++) {
            float u = Math.clamp(f.u(i), u0, u1), v = Math.clamp(f.v(i), v0, v1);
            // the corners next to this one, along each direction of the texture
            int a = i + 1 & 3, b = i + 3 & 3;
            if (Math.abs(f.u(a) - f.u(i)) < Math.abs(f.u(b) - f.u(i))) {
                a = b;
                b = i + 1 & 3;
            }
            float s = part(u, f.u(i), f.u(a)), t = part(v, f.v(i), f.v(b));
            out.pos(i, f.x(i) + (f.x(a) - f.x(i)) * s + (f.x(b) - f.x(i)) * t, f.y(i) + (f.y(a) - f.y(i)) * s + (f.y(b) - f.y(i)) * t,
                    f.z(i) + (f.z(a) - f.z(i)) * s + (f.z(b) - f.z(i)) * t);
            out.uv(i, u, v);
        }
        TextureAtlasSprite to = rule.sprite(tile, now);
        if (to == null) to = now;
        if (to != now) replace(out, now, to);
        TextureAtlasSprite lit = glow ? look.slice(to).glow : null;
        if (lit != null) glow(out, to, lit);
        out.done();
    }

    private static float part(float at, float from, float to) { return to == from ? 0 : (at - from) / (to - from); }

    // laid over the block's own texture

    private void over(Rule rule, Face f, TextureAtlasSprite now, boolean glow) {
        if (rule.method != Method.OVERLAY) {
            lay(rule, f, now, pick(rule, f, now), glow);
            return;
        }
        turn(rule, f);
        int sides = 0;
        for (int i = 0; i < 4; i++) if (spreads(rule, f, turned[i], null)) sides |= 1 << i;
        if (sides == 5 || sides == 10) {
            lay(rule, f, now, EDGES[sides & 3], glow);
            lay(rule, f, now, EDGES[sides & 12], glow);
        } else if (sides != 0) lay(rule, f, now, EDGES[sides], glow);
        for (int i = 0; i < 4; i++) {
            int next = i + 1 & 3;
            if ((sides & (1 << i | 1 << next)) == 0 && (open(rule, f, turned[i]) || open(rule, f, turned[next])) && spreads(rule, f, turned[i], turned[next]))
                lay(rule, f, now, CORNERS[i], glow);
        }
    }

    private void lay(Rule rule, Face f, TextureAtlasSprite now, int tile, boolean glow) {
        TextureAtlasSprite s = tile < 0 ? null : rule.sprite(tile, null);
        if (s == null) return;
        Face out = f.copy();
        move(out, now, s);
        out.over(rule, s, pos);
        out.done();
        TextureAtlasSprite lit = glow ? look.slice(s).glow : null;
        if (lit == null) return;
        out = f.copy();
        move(out, now, lit);
        out.over(rule, lit, pos);
        out.glow();
        out.done();
    }

    /** Whether the block there comes over the edge of this one. */
    private boolean spreads(Rule rule, Face f, Direction a, Direction b) {
        at.setWithOffset(pos, a);
        if (b != null) at.move(b);
        BlockState other = f.seen(level.getBlockState(at), at, f.side(), state, pos);
        if (other.isAir() || !other.isCollisionShapeFullBlock(level, at)) return false;
        if (rule.connectBlocks == null && rule.connectTiles == null) {
            if (base(rule, f, other)) return false;
        } else if (rule.connectBlocks != null && !rule.connectBlocks.test(other) || rule.connectTiles != null && !has(rule.connectTiles, f, other)) return false;
        return !covered(f);
    }

    /** Whether the block there is of the same kind as this, with that side in the open. */
    private boolean open(Rule rule, Face f, Direction a) {
        at.setWithOffset(pos, a);
        return base(rule, f, f.seen(level.getBlockState(at), at, f.side(), state, pos)) && !covered(f);
    }

    private boolean base(Rule rule, Face f, BlockState other) { return !other.isAir() && rule.isFor(other) && (rule.forTiles == null || has(rule.forTiles, f, other)); }

    private boolean has(Set<Identifier> any, Face f, BlockState other) {
        TextureAtlasSprite s = look.rules.side(other, f.side());
        return s != null && any.contains(s.contents().name());
    }

    private boolean covered(Face f) { return level.getBlockState(front.setWithOffset(at, f.side())).isSolidRender(); }
}
