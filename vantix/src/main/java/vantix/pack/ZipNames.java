package vantix.pack;

import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.IoSupplier;
import org.jspecify.annotations.Nullable;
import vantix.Vantix;

import java.io.InputStream;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Everything in a zipped pack, in order of name. The game goes through the whole zip each time it wants one folder; here a
 * folder is one stretch of the list, found by halving.
 */
public final class ZipNames {
    /** An open zip that knows its names. */
    public interface Holder {
        @Nullable ZipNames vantix$names();
    }

    final ZipFile zip;
    private final String[] names;
    private final ZipEntry[] entries;

    public ZipNames(ZipFile zip) {
        this.zip = zip;
        List<? extends ZipEntry> all = zip.stream().sorted(Comparator.comparing(ZipEntry::getName)).toList();
        entries = all.toArray(ZipEntry[]::new);
        names = new String[entries.length];
        for (int i = 0; i < names.length; i++) names[i] = entries[i].getName();
    }

    /** The first place with this name or a later one. */
    private int from(String name) {
        int low = 0, high = names.length;
        while (low < high) {
            int middle = low + high >>> 1;
            if (names[middle].compareTo(name) < 0) low = middle + 1;
            else high = middle;
        }
        return low;
    }

    public @Nullable IoSupplier<InputStream> get(String name) {
        int at = Arrays.binarySearch(names, name);
        if (at < 0) return null;
        // a zip can hold a name twice, and the last one counts
        while (at + 1 < names.length && names[at + 1].equals(name)) at++;
        return IoSupplier.create(zip, entries[at]);
    }

    /** The folders right under this one that can be a namespace. */
    public Set<String> namespaces(String root) {
        Set<String> found = new HashSet<>();
        int i = from(root);
        while (i < names.length && names[i].startsWith(root)) {
            int end = names[i].indexOf('/', root.length());
            String name = end < 0 ? names[i].substring(root.length()) : names[i].substring(root.length(), end);
            if (Identifier.isValidNamespace(name)) {
                if (!name.isEmpty()) found.add(name);
            } else Vantix.LOG.warn("Ignoring the namespace {} in {}: only [a-z0-9_.-] can be in it", name, zip.getName());
            // '0' comes right after '/', so this is the first name past the folder
            i = end < 0 ? i + 1 : from(root + name + '0');
        }
        return found;
    }

    public void list(String root, String namespace, String folder, PackResources.ResourceOutput output) {
        String prefix = root + folder + "/";
        for (int i = from(prefix); i < names.length && names[i].startsWith(prefix); i++) {
            if (entries[i].isDirectory()) continue;
            String path = names[i].substring(root.length());
            Identifier id = Identifier.tryBuild(namespace, path);
            if (id != null) output.accept(id, IoSupplier.create(zip, entries[i]));
            else Vantix.LOG.warn("Ignoring {}:{} in {}: that isn't a valid path", namespace, path, zip.getName());
        }
    }
}
