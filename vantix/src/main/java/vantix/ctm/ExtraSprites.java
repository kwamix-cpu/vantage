package vantix.ctm;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

import java.util.HashSet;
import java.util.Set;

/** Puts the tiles of connected textures, and the glowing parts of other textures, with the textures the game has already. */
public record ExtraSprites(boolean blocks) implements SpriteSource {
    @Override public void run(ResourceManager files, Output out) {
        Rules rules = Rules.of(files);
        Set<Identifier> had = new HashSet<>();
        out.removeAll(id -> {
            had.add(id);
            return false;
        });
        if (blocks) for (Rule rule : rules.all) for (Identifier tile : rule.tiles)
            if (tile != Rule.SKIP && tile != Rule.DEFAULT && !had.contains(tile)) {
                if (add(files, out, tile)) had.add(tile);
                else Rules.LOG.warn("{}: there's no tile {}", rule.id, tile);
            }
        if (rules.glow != null) for (Identifier id : had) if (!id.getPath().endsWith(rules.glow)) add(files, out, id.withSuffix(rules.glow));
    }

    /** Tiles are next to the file that says how to use them, or with the game's textures. */
    private static boolean add(ResourceManager files, Output out, Identifier id) {
        if (id.getNamespace().equals(OwnTiles.NAMESPACE)) {
            var made = OwnTiles.tile(files, id);
            if (made != null) out.add(id, made);
            return made != null;
        }
        var file = files.getResource(id.withPath(p -> (p.startsWith("optifine/") ? "" : "textures/") + p + ".png"));
        file.ifPresent(f -> out.add(id, f));
        return file.isPresent();
    }

    /** Never written to a file. */
    @Override public MapCodec<? extends SpriteSource> codec() { return MapCodec.unit(this); }
}
