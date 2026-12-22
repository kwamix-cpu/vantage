package vantage.compat;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModOrigin;
import net.fabricmc.loader.api.metadata.Person;
import net.minecraft.client.gui.screens.Screen;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/** The other people's mods inside Vantage's jar: which they are, who made them, and their settings. */
public final class Bundled {
    private static List<ModContainer> all;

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

    /** Mod Menu leaves these out: only Vantage and Vantix are listed. */
    public static boolean unlisted(ModContainer mod) {
        return !mod.getMetadata().getId().equals("vantix") && inside(mod);
    }

    /** The mods Vantage's jar carries, by name, without the libraries that those carry themselves. */
    public static List<ModContainer> all() {
        if (all == null)
            all = FabricLoader.getInstance().getAllMods().stream()
                    .filter(m -> m.getOrigin().getKind() == ModOrigin.Kind.NESTED && m.getOrigin().getParentModId().equals("vantage"))
                    .sorted(Comparator.comparing(m -> m.getMetadata().getName(), String.CASE_INSENSITIVE_ORDER)).toList();
        return all;
    }

    /** Who made it, its licence and its version. */
    public static String credit(ModContainer mod) {
        var meta = mod.getMetadata();
        String by = meta.getAuthors().stream().map(Person::getName).limit(3).collect(Collectors.joining(", "));
        String licence = String.join(", ", meta.getLicense());
        return (by.isEmpty() ? "" : "By " + by + ". ") + (licence.isEmpty() ? "" : licence + ". ") + "Version " + meta.getVersion().getFriendlyString();
    }

    /** Where its source or its page is, or null. */
    public static String link(ModContainer mod) {
        var contact = mod.getMetadata().getContact();
        for (String key : List.of("sources", "homepage", "issues")) {
            String url = contact.get(key).orElse("");
            if (url.startsWith("https://")) return url;
        }
        return null;
    }

    public static boolean hasSettings(ModContainer mod) {
        try {
            return (boolean) Class.forName("com.terraformersmc.modmenu.ModMenu").getMethod("hasConfigScreen", String.class).invoke(null, mod.getMetadata().getId());
        } catch (Throwable t) {
            return false;
        }
    }

    /** Its own settings screen, which goes back to the one given, or null. */
    public static Screen settings(ModContainer mod, Screen parent) {
        try {
            return (Screen) Class.forName("com.terraformersmc.modmenu.ModMenu").getMethod("getConfigScreen", String.class, Screen.class)
                    .invoke(null, mod.getMetadata().getId(), parent);
        } catch (Throwable t) {
            vantage.Vantage.LOG.warn("Couldn't open the settings of {}", mod.getMetadata().getId(), t);
            return null;
        }
    }
}
