import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Makes an unpacked Polydium jar run without OneConfig: its notifications go to Notices, its settings to the
 * PolydiumConfig in ../src, and OneConfig is dropped from the mods it needs.
 * Usage: Port.java (unpacked jar)
 */
public class Port {
    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        String client = "org/polyfrost/polydium/client/", notices = client + "Notices", api = "org/polyfrost/oneconfig/api/";
        Map<String, String> names = Map.of(api + "notifications/v1/Notifications", notices, api + "notifications/v1/Notification", notices,
                api + "config/v1/Config", client + "PolydiumConfig");
        for (String name : new String[] {client + "perf/RawGl", "org/polyfrost/polydium/mixin/client/compat/cwb/MixinCwbSodiumBorderlessOption"}) {
            Path file = root.resolve(name + ".class");
            ClassWriter out = new ClassWriter(0);
            new ClassReader(Files.readAllBytes(file)).accept(new ClassRemapper(out, new SimpleRemapper(Opcodes.ASM9, names)), 0);
            Files.write(file, out.toByteArray());
        }

        Path json = root.resolve("fabric.mod.json");
        String meta = Files.readString(json), changed = meta.replaceFirst(",\\s*\"oneconfigv1\"\\s*:\\s*\"[^\"]*\"", "");
        if (meta.equals(changed)) throw new IllegalStateException("fabric.mod.json has no oneconfigv1 to drop");
        Files.writeString(json, changed);

        // anything else that still needs OneConfig would crash the game (the settings' annotations are ignored at run time)
        try (Stream<Path> files = Files.walk(root)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".class")).toList())
                if (!p.endsWith("PolydiumToggles.class") && new String(Files.readAllBytes(p), StandardCharsets.ISO_8859_1).contains("polyfrost/oneconfig"))
                    throw new IllegalStateException(p + " still uses OneConfig");
        }
    }
}
