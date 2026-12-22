package vantix.ctm;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vantix.compat.BlockLooks;
import vantix.config.Prefs;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What the resource packs in use say about connected and glowing textures (2.0.0-beta.6). Read once each time the packs
 * are, by whichever part of loading needs it first.
 */
public final class Rules {
    /** Whoever installs the mod this is like keeps that one's. */
    public static final boolean ELSEWHERE = FabricLoader.getInstance().isModLoaded("continuity");
    static final Logger LOG = LoggerFactory.getLogger("Vantix/Connected textures");

    private static ResourceManager lastFrom;
    private static Rules last;

    public static synchronized Rules of(ResourceManager files) {
        if (files != lastFrom) {
            last = new Rules(files);
            lastFrom = files;
        }
        return last;
    }

    public final Rule[] all;
    /** The end of the name of textures that glow, or null without any. */
    public final String glow;
    private final Map<BlockState, TextureAtlasSprite[]> sides = new ConcurrentHashMap<>();

    private Rules(ResourceManager files) {
        Map<String, Integer> packs = new HashMap<>();
        files.listPacks().forEach(p -> packs.put(p.packId(), packs.size()));
        List<Rule> rules = new ArrayList<>();
        files.listResources("optifine/ctm", id -> id.getPath().endsWith(".properties")).forEach((id, file) -> {
            Properties p = new Properties();
            try (Reader in = file.openAsReader()) {
                p.load(in);
                Rule rule = Rule.read(id, packs.getOrDefault(file.sourcePackId(), 0), p, files);
                if (rule != null) rules.add(rule);
            } catch (Rule.Wrong e) {
                LOG.warn("{} in {} isn't used: {}", id, file.sourcePackId(), e.getMessage());
            } catch (IOException | IllegalArgumentException e) {
                LOG.warn("Couldn't read {} in {}", id, file.sourcePackId(), e);
            }
        });
        if (Prefs.World.OWN_TILES.on() && !ELSEWHERE) OwnTiles.add(rules, files);
        all = rules.toArray(Rule[]::new);
        Arrays.sort(all);
        glow = glow(files);
        if (all.length > 0) LOG.info("{} rules for connected textures", all.length);
    }

    /** Those of the packs in use, or null before the first. */
    public static synchronized Rules now() { return last; }

    public boolean nothing() { return ELSEWHERE || all.length == 0 && glow == null; }

    private static String glow(ResourceManager files) {
        var file = files.getResource(Identifier.withDefaultNamespace("optifine/emissive.properties"));
        if (file.isEmpty()) return null;
        Properties p = new Properties();
        try (Reader in = file.get().openAsReader()) {
            p.load(in);
        } catch (IOException | IllegalArgumentException e) {
            LOG.warn("Couldn't read which textures glow", e);
        }
        String s = p.getProperty("suffix.emissive", "").trim();
        return s.isEmpty() ? null : s;
    }

    /** One of the textures of blocks, or null if it isn't there. */
    static TextureAtlasSprite sprite(Identifier id) { return in((TextureAtlas) Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS), id); }

    private static TextureAtlasSprite in(TextureAtlas atlas, Identifier id) {
        TextureAtlasSprite s = atlas.getSprite(id);
        return s.contents().name().equals(id) ? s : null;
    }

    /** The glowing part of a texture, or null. */
    public TextureAtlasSprite glow(TextureAtlasSprite of) {
        if (glow == null || !(Minecraft.getInstance().getTextureManager().getTexture(of.atlasLocation()) instanceof TextureAtlas atlas)) return null;
        return in(atlas, of.contents().name().withSuffix(glow));
    }

    /** The texture a block has on a side, for blocks that join because they look alike. */
    TextureAtlasSprite side(BlockState state, Direction side) {
        return sides.computeIfAbsent(state, BlockLooks::sides)[side.ordinal()];
    }
}
