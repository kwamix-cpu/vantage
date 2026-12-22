package vantage.compat;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModOrigin;

import java.util.Set;

/** Which mods come from inside Vantage's jar. */
public final class Bundled {
    /** Mod Menu lists these: Vantix, and Simple Voice Chat, which is somebody else's mod as it is. */
    private static final Set<String> LISTED = Set.of("vantix", "voicechat");

    private Bundled() {}

    /** Loaded from inside Vantage's jar, itself or in one of the mods there. A copy of your own in the mods folder isn't. */
    public static boolean inside(ModContainer mod) {
        for (int depth = 0; mod != null && depth < 8; depth++) {
            ModOrigin from = mod.getOrigin();
            if (from.getKind() != ModOrigin.Kind.NESTED) return false;
            if (from.getParentModId().equals("vantage")) return true;
            mod = FabricLoader.getInstance().getModContainer(from.getParentModId()).orElse(null);
        }
        return false;
    }

    public static boolean unlisted(ModContainer mod) { return !LISTED.contains(mod.getMetadata().getId()) && inside(mod); }
}
