package vantix.pack;

import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import vantix.Vantix;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Shaders in resource packs for versions before 26.3 don't work and would leave everything black. The next pack's or the game's own is used in place of one. */
public final class OldShaders {
    private OldShaders() {}

    private static final Pattern NUMBERED = Pattern.compile("layout\\s*\\(\\s*location");

    public static Map<Identifier, Resource> replace(Map<Identifier, Resource> all, ResourceManager from) {
        Map<Identifier, Resource> out = new HashMap<>();
        all.forEach((name, r) -> {
            if (r.sourcePackId().equals("vanilla") || !old(name, r)) return;
            List<Resource> packs = from.getResourceStack(name);
            for (int i = packs.size() - 2; i >= 0; i--) {
                Resource other = packs.get(i);
                if (old(name, other)) continue;
                Vantix.LOG.warn("{} in the resource pack {} is for versions before 26.3. The one of {} is used", name, r.sourcePackId(), other.sourcePackId());
                out.put(name, other);
                return;
            }
        });
        if (out.isEmpty()) return all;
        all.forEach(out::putIfAbsent);
        return out;
    }

    private static boolean old(Identifier name, Resource r) {
        String source, path = name.getPath();
        try {
            source = r.readAllAsString();
        } catch (IOException e) {
            return false;
        }
        // the old way to use a shared part, those had a version of their own, and what goes in and out had no numbers
        if (source.contains("#moj_import")) return true;
        if (path.endsWith(".glsl")) return source.contains("#version");
        return (path.endsWith(".vsh") || path.endsWith(".fsh")) && !NUMBERED.matcher(source).find();
    }
}
