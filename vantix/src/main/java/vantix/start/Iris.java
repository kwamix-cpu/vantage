package vantix.start;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Properties;

/** Which shaders are set in Iris, from its file because this is asked before it has started. */
final class Iris {
    private Iris() {}

    private static final boolean THERE = FabricLoader.getInstance().isModLoaded("iris");
    /** From 26.3 on Iris can use Vulkan too. On 26.2 another mod can bring that, and before there's no way. */
    static final boolean VULKAN = THERE && Graphics.HERE && (FabricLoader.getInstance().isModLoaded("polydium-iris-vulkan")
            || !FabricLoader.getInstance().getRawGameVersion().startsWith("26.2"));

    private static Properties read() {
        Properties p = new Properties();
        if (THERE) try (InputStream in = Files.newInputStream(FabricLoader.getInstance().getConfigDir().resolve("iris.properties"))) {
            p.load(in);
        } catch (IOException | IllegalArgumentException ignored) {
            // no shaders then
        }
        return p;
    }

    /** Whether shaders were picked, and maybe turned off since. */
    static boolean picked() {
        String pack = read().getProperty("shaderPack", "");
        return !pack.isEmpty() && !pack.equals("(internal)");
    }

    static boolean on() { return picked() && !"false".equals(read().getProperty("enableShaders")); }

    /** Whether there are shaders that wouldn't work with Vulkan. */
    static boolean lost() { return !VULKAN && on(); }
}
