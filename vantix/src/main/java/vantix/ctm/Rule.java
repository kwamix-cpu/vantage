package vantix.ctm;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.Nameable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One .properties file of a resource pack, in the format OptiFine made for connected textures: which faces it's for, and
 * how to pick the tile that's shown there.
 */
public final class Rule implements Comparable<Rule> {
    enum Connect { BLOCK, TILE, STATE }

    /** What the sides of the tile line up with: the world, the way a log lies, or the texture as it's turned there. */
    enum Turn { NONE, STATE_AXIS, TEXTURE }

    /** Tiles that aren't a picture: leave the face to the next rule, or as it was. */
    static final Identifier SKIP = Identifier.fromNamespaceAndPath("vantix", "skip"), DEFAULT = Identifier.fromNamespaceAndPath("vantix", "default");

    final Identifier id;
    private final int pack;
    final Method method;
    final boolean over;
    /** The textures it's for, or null for any. */
    final Set<Identifier> forTiles;
    /** The blocks it's for, or null for any. */
    final Predicate<BlockState> forBlocks;
    final List<Identifier> tiles;
    final Set<Direction> faces;
    private final Predicate<Identifier> biomes;
    private final int[] heights;
    private final Predicate<String> name;
    private final int weight;
    private final boolean first;
    final Connect connect;
    final Turn turn;
    final boolean innerSeams;
    /** For compact ones: the tile to use whole in place of each of the 47. */
    final int[] whole;
    final int width, height;
    /** How many sides of a block get the same tile: 1, 2 or 6. */
    final int same;
    final int[] weights;
    final int total, loops;
    final boolean linked;
    /** What an overlay comes from. */
    final Set<Identifier> connectTiles;
    final Predicate<BlockState> connectBlocks;
    public final int tint;
    public final BlockState tintBlock;
    public final boolean seeThrough;

    /** Those of the tiles in the game, once they're there. */
    private volatile TextureAtlasSprite[] sprites;

    /** Something in the file that can't be used, said in the log. */
    static final class Wrong extends Exception {
        Wrong(String what) { super(what, null, false, false); }
    }

    private final Properties p;

    /** Null when the file says not to be used. */
    static Rule read(Identifier id, int pack, Properties p, ResourceManager files) throws Wrong {
        if (Boolean.parseBoolean(p.getProperty("optifineOnly", "").trim()) || !fits(id, p.getProperty("resourceCondition"), files)) return null;
        return new Rule(id, pack, p);
    }

    private Rule(Identifier id, int pack, Properties p) throws Wrong {
        this.id = id;
        this.pack = pack;
        this.p = p;
        String how = get("method", "ctm");
        over = how.equals("overlay") || how.startsWith("overlay_");
        method = Method.named(how.startsWith("overlay_") ? how.substring(8) : how);
        if (method == null) throw new Wrong("there's no method '" + how + "'");

        Set<Identifier> textures = textures("matchTiles");
        Predicate<BlockState> blocks = blocks("matchBlocks");
        if (textures == null && blocks == null) {
            // the name of the file says what it's for
            String file = id.getPath().substring(id.getPath().lastIndexOf('/') + 1).replace(".properties", "");
            if (file.startsWith("block_")) blocks = blocks(file.substring(6).split(" "), "the file's name");
            else textures = Set.of(texture(file));
        }
        forTiles = textures;
        forBlocks = blocks;

        width = whole("width", 0);
        height = whole("height", 0);
        tiles = tiles();
        int need = method == Method.REPEAT ? width * height : method.tiles;
        if (method == Method.REPEAT && need <= 0) throw new Wrong("it needs a width and a height");
        if (need < 0 ? tiles.size() < -need : tiles.size() != need)
            throw new Wrong("'" + how + "' needs " + (need < 0 ? "at least " + -need : need) + " tiles, not " + tiles.size());

        faces = faces();
        biomes = biomes();
        heights = heights();
        name = name();
        weight = whole("weight", 0);
        first = p.containsKey("prioritize") ? is("prioritize") : forTiles != null;
        connect = pick("connect", Connect.class, forBlocks != null ? Connect.BLOCK : Connect.TILE);
        turn = pick("orient", Turn.class, method == Method.REPEAT ? Turn.NONE : Turn.TEXTURE);
        innerSeams = is("innerSeams");
        same = switch (get("symmetry", "none")) { case "opposite" -> 2; case "all" -> 6; default -> 1; };
        linked = is("linked");
        loops = Math.clamp(whole("randomLoops", 0), 0, 9);
        weights = weights();
        int sum = 0;
        for (int w : weights) sum += w;
        total = sum;
        whole = replaced();

        connectTiles = textures("connectTiles");
        connectBlocks = blocks("connectBlocks");
        tint = whole("tintIndex", -1);
        String from = p.getProperty("tintBlock");
        Block block = from == null ? null : block(from.trim());
        tintBlock = block == null ? null : block.defaultBlockState();
        seeThrough = get("layer", "cutout").equals("translucent");
    }

    /** The one to try first comes first. */
    @Override public int compareTo(Rule o) {
        if (first != o.first) return first ? -1 : 1;
        int c = Integer.compare(o.weight, weight);
        if (c == 0) c = Integer.compare(o.pack, pack);
        return c != 0 ? c : id.compareTo(o.id);
    }

    boolean isFor(BlockState state) { return forBlocks == null || forBlocks.test(state); }

    /** Whether it's for this place. The blocks and textures were looked at before. */
    boolean here(BlockGetter level, BlockPos pos, Direction side) {
        if (faces != null && !faces.contains(side)) return false;
        if (heights != null) {
            boolean in = false;
            for (int i = 0; i < heights.length; i += 2) in |= pos.getY() >= heights[i] && pos.getY() <= heights[i + 1];
            if (!in) return false;
        }
        if (biomes != null) {
            var biome = level.hasBiomes() ? level.getBiomeFabric(pos) : null;
            if (biome == null || !biomes.test(biome.unwrapKey().map(k -> k.identifier()).orElse(null))) return false;
        }
        if (name != null) {
            var entity = level.getBlockEntity(pos);
            if (!(entity instanceof Nameable n) || !n.hasCustomName() || !name.test(n.getCustomName().getString())) return false;
        }
        return true;
    }

    /** The picture of a tile, or null to leave the face to the next rule. */
    TextureAtlasSprite sprite(int tile, TextureAtlasSprite now) {
        TextureAtlasSprite[] s = sprites;
        if (s == null) {
            s = new TextureAtlasSprite[tiles.size()];
            for (int i = 0; i < s.length; i++) {
                Identifier t = tiles.get(i);
                if (t != SKIP && t != DEFAULT) s[i] = Rules.sprite(t);
            }
            sprites = s;
        }
        if (tile < 0) return null;
        return tiles.get(tile) == DEFAULT ? now : s[tile];
    }

    // reading the file

    private String get(String key, String or) {
        String s = p.getProperty(key);
        return s == null || s.isBlank() ? or : s.trim().toLowerCase(Locale.ROOT);
    }

    private boolean is(String key) { return get(key, "false").equals("true"); }

    private int whole(String key, int or) throws Wrong {
        String s = get(key, null);
        try {
            return s == null ? or : Integer.parseInt(s);
        } catch (NumberFormatException e) {
            throw new Wrong(key + " isn't a number: " + s);
        }
    }

    private <E extends Enum<E>> E pick(String key, Class<E> of, E or) throws Wrong {
        String s = get(key, null);
        if (s == null) return or;
        for (E e : of.getEnumConstants()) if (e.name().equalsIgnoreCase(s)) return e;
        throw new Wrong("there's no " + key + " '" + s + "'");
    }

    private String[] list(String key) {
        String s = p.getProperty(key);
        return s == null || s.isBlank() ? null : s.trim().split("[ ,\t]+");
    }

    private static Identifier id(String namespace, String path) throws Wrong {
        Identifier id = Identifier.tryBuild(namespace, path);
        if (id == null) throw new Wrong("'" + path + "' can't be the name of a file");
        return id;
    }

    /** A texture the way the game names it. */
    private Identifier texture(String s) throws Wrong {
        if (s.endsWith(".png")) s = s.substring(0, s.length() - 4);
        int colon = s.indexOf(':');
        String in = colon < 0 ? "minecraft" : s.substring(0, colon), path = file(s.substring(colon + 1));
        if (path.startsWith("textures/")) path = path.substring(9);
        else if (path.indexOf('/') < 0) path = "block/" + path;
        return id(colon < 0 && s.startsWith("./") ? id.getNamespace() : in, path);
    }

    /** The short ways to write where a file is. */
    private String file(String s) {
        if (s.startsWith("assets/minecraft/")) return s.substring(17);
        if (s.startsWith("./")) return folder() + s.substring(2);
        return s.startsWith("~/") ? "optifine/" + s.substring(2) : s;
    }

    private String folder() { return id.getPath().substring(0, id.getPath().lastIndexOf('/') + 1); }

    private Set<Identifier> textures(String key) throws Wrong {
        String[] all = list(key);
        if (all == null) return null;
        Set<Identifier> out = new HashSet<>();
        for (String s : all) out.add(texture(s));
        return out;
    }

    private static Block block(String s) {
        Identifier id = Identifier.tryParse(s);
        return id == null ? null : BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
    }

    private Predicate<BlockState> blocks(String key) {
        String[] all = p.getProperty(key) == null ? null : p.getProperty(key).trim().split("\\s+");
        return all == null || all[0].isEmpty() ? null : blocks(all, key);
    }

    /** Such as "stone minecraft:oak_slab:type=top,double". Blocks this version doesn't have are left out. */
    private Predicate<BlockState> blocks(String[] all, String key) {
        List<Predicate<BlockState>> any = new ArrayList<>();
        Set<Block> plain = new HashSet<>();
        for (String s : all) {
            String[] part = s.split(":");
            int at = part.length > 1 && part[1].indexOf('=') < 0 ? 2 : 1;
            Block block = block(at == 2 ? part[0] + ":" + part[1] : part[0]);
            if (block == null) {
                Rules.LOG.warn("{}: there's no block '{}' for {}", id, s, key);
                continue;
            }
            Predicate<BlockState> is = null;
            for (int i = at; i < part.length; i++) {
                String[] kv = part[i].split("=", 2);
                Property<?> property = block.getStateDefinition().getProperty(kv[0]);
                if (property == null || kv.length < 2) {
                    Rules.LOG.warn("{}: '{}' doesn't say anything about that block in {}", id, part[i], key);
                    continue;
                }
                Set<Object> values = new HashSet<>();
                for (String v : kv[1].split(",")) property.getValue(v).ifPresent(values::add);
                Predicate<BlockState> one = state -> values.contains(state.getValue(property));
                is = is == null ? one : is.and(one);
            }
            if (is == null) plain.add(block);
            else {
                Predicate<BlockState> also = is;
                any.add(state -> state.is(block) && also.test(state));
            }
        }
        return state -> {
            if (plain.contains(state.getBlock())) return true;
            for (Predicate<BlockState> one : any) if (one.test(state)) return true;
            return false;
        };
    }

    private static final Pattern RANGE = Pattern.compile("(\\d+)-(\\d+)");

    private List<Identifier> tiles() throws Wrong {
        String[] all = list("tiles");
        if (all == null) throw new Wrong("it has no tiles");
        List<Identifier> out = new ArrayList<>();
        for (String s : all) {
            if (s.endsWith(".png")) s = s.substring(0, s.length() - 4);
            Matcher range = RANGE.matcher(s);
            if (s.equals("<skip>")) out.add(SKIP);
            else if (s.equals("<default>")) out.add(DEFAULT);
            else if (range.matches()) {
                int from = Integer.parseInt(range.group(1)), to = Integer.parseInt(range.group(2));
                if (to < from || to - from > 4096) throw new Wrong("'" + s + "' isn't a range of tiles");
                for (int i = from; i <= to; i++) out.add(id(id.getNamespace(), folder() + i));
            } else if (s.indexOf('/') < 0 && s.indexOf(':') < 0) out.add(id(id.getNamespace(), folder() + s));
            else {
                int colon = s.indexOf(':');
                String path = file(s.substring(colon + 1));
                out.add(id(colon >= 0 ? s.substring(0, colon) : s.startsWith("./") ? id.getNamespace() : "minecraft",
                        path.startsWith("textures/") ? path.substring(9) : path));
            }
        }
        return out;
    }

    private Set<Direction> faces() throws Wrong {
        String[] all = list("faces");
        if (all == null) return null;
        Set<Direction> out = EnumSet.noneOf(Direction.class);
        for (String s : all) switch (s.toLowerCase(Locale.ROOT)) {
            case "all" -> { return null; }
            case "sides" -> Direction.Plane.HORIZONTAL.forEach(out::add);
            case "top" -> out.add(Direction.UP);
            case "bottom" -> out.add(Direction.DOWN);
            default -> {
                Direction d = Direction.byName(s.toLowerCase(Locale.ROOT));
                if (d == null) throw new Wrong("there's no side '" + s + "'");
                out.add(d);
            }
        }
        return out;
    }

    private Predicate<Identifier> biomes() {
        String[] all = list("biomes");
        if (all == null) return null;
        boolean not = all[0].startsWith("!");
        Set<Identifier> named = new HashSet<>();
        for (String s : all) {
            Identifier id = Identifier.tryParse((s.startsWith("!") ? s.substring(1) : s).toLowerCase(Locale.ROOT));
            if (id != null) named.add(id);
        }
        return id -> named.contains(id) != not;
    }

    private static final Pattern HEIGHTS = Pattern.compile("\\(?(-?\\d+)\\)?(?:(-|\\.\\.)\\(?(-?\\d+)?\\)?)?");

    private int[] heights() throws Wrong {
        String[] all = list("heights");
        if (all == null) {
            if (!p.containsKey("minHeight") && !p.containsKey("maxHeight")) return null;
            return new int[]{whole("minHeight", Integer.MIN_VALUE), whole("maxHeight", Integer.MAX_VALUE)};
        }
        int[] out = new int[all.length * 2];
        for (int i = 0; i < all.length; i++) {
            Matcher m = HEIGHTS.matcher(all[i]);
            if (!m.matches()) throw new Wrong("'" + all[i] + "' isn't a range of heights");
            int from = Integer.parseInt(m.group(1)), to = m.group(2) == null ? from : m.group(3) == null ? Integer.MAX_VALUE : Integer.parseInt(m.group(3));
            out[i * 2] = Math.min(from, to);
            out[i * 2 + 1] = Math.max(from, to);
        }
        return out;
    }

    private Predicate<String> name() throws Wrong {
        String s = p.getProperty("name");
        if (s == null || s.isEmpty()) return null;
        int colon = s.indexOf(':');
        String kind = colon < 0 ? "" : s.substring(0, colon), rest = s.substring(colon + 1);
        try {
            return switch (kind) {
                case "regex" -> Pattern.compile(rest).asMatchPredicate();
                case "iregex" -> Pattern.compile(rest, Pattern.CASE_INSENSITIVE).asMatchPredicate();
                case "pattern", "ipattern" -> Pattern.compile("\\Q" + rest.replace("*", "\\E.*\\Q").replace("?", "\\E.\\Q") + "\\E",
                        kind.equals("ipattern") ? Pattern.CASE_INSENSITIVE : 0).asMatchPredicate();
                default -> s::equals;
            };
        } catch (IllegalArgumentException e) {
            throw new Wrong("'" + rest + "' isn't a pattern");
        }
    }

    private int[] weights() throws Wrong {
        String[] all = method == Method.RANDOM ? list("weights") : null;
        if (all == null) return new int[0];
        List<Integer> out = new ArrayList<>();
        try {
            for (String s : all) {
                Matcher m = RANGE.matcher(s);
                if (m.matches()) for (int i = Integer.parseInt(m.group(1)); i <= Integer.parseInt(m.group(2)) && out.size() < tiles.size(); i++) out.add(i);
                else out.add(Math.max(0, Integer.parseInt(s)));
            }
        } catch (NumberFormatException e) {
            throw new Wrong("a weight isn't a number");
        }
        // tiles without one get the average
        int sum = 0;
        for (int w : out) sum += w;
        int average = Math.max(1, sum / out.size());
        while (out.size() < tiles.size()) out.add(average);
        int[] w = out.stream().limit(tiles.size()).mapToInt(i -> i).toArray();
        int all2 = 0;
        for (int i : w) all2 += i;
        return all2 == 0 ? new int[0] : w;
    }

    private int[] replaced() {
        if (method != Method.COMPACT) return null;
        int[] out = null;
        for (String key : p.stringPropertyNames()) {
            if (!key.startsWith("ctm.")) continue;
            try {
                int which = Integer.parseInt(key.substring(4)), by = Integer.parseInt(p.getProperty(key).trim());
                if (which < 0 || which > 46 || by < 0 || by >= tiles.size()) {
                    Rules.LOG.warn("{}: there's no tile {} to use for {}", id, by, key);
                    continue;
                }
                if (out == null) java.util.Arrays.fill(out = new int[47], -1);
                out[which] = by;
            } catch (NumberFormatException e) {
                Rules.LOG.warn("{}: {} isn't a tile", id, key);
            }
        }
        return out;
    }

    /** Some rules are only meant for the game's own textures, and not for those another pack has in their place. */
    private static boolean fits(Identifier id, String when, ResourceManager files) throws Wrong {
        if (when == null || when.isBlank()) return true;
        for (String one : when.trim().split("\\|")) {
            int at = one.indexOf('@');
            Identifier file = Identifier.tryParse(at < 0 ? one : one.substring(0, at));
            if (file == null) throw new Wrong("'" + one + "' isn't a file");
            String pack = at < 0 || one.endsWith("@default") ? "vanilla" : one.substring(at + 1);
            var there = files.getResource(file);
            if (there.isEmpty() || !there.get().sourcePackId().equals(pack)) return false;
        }
        return true;
    }
}
