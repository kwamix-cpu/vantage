package vantix.start;

import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import org.lwjgl.system.APIUtil;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.SharedLibrary;
import oshi.SystemInfo;

import java.io.IOException;
import java.nio.ByteBuffer;

/** Looks which graphics cards there are, for {@link Graphics}. On its own because that's there before the libraries are. */
public final class Cards implements PreLaunchEntrypoint {
    @Override public void onPreLaunch() {
        if (!Graphics.HERE) return;
        boolean known = Graphics.able() != null;
        look();
        if (known || Graphics.able() == null) return;
        try {
            Graphics.choose();
        } catch (IOException | RuntimeException e) {
            Graphics.LOG.warn("Couldn't choose between Vulkan and OpenGL, the game does", e);
        }
    }

    static void look() {
        if (System.getProperty("os.name", "").startsWith("Windows")) both();
        if (Graphics.able() != null) return;
        try {
            boolean dedicated = false;
            for (var card : new SystemInfo().getHardware().getGraphicsCards()) dedicated |= Dedicated.is(card.getVendor() + " " + card.getName());
            Graphics.cards(dedicated);
        } catch (RuntimeException | LinkageError e) {
            Graphics.LOG.warn("Couldn't find out which graphics cards there are", e);
        }
    }

    /** With two cards AMD's driver only shows Vulkan the slower one, unless it's told not to. Players who set the game to save power get that. */
    private static void both() {
        try (SharedLibrary windows = APIUtil.apiCreateLibrary("kernel32")) {
            if (saving()) return;
            ByteBuffer key = MemoryUtil.memUTF16("DISABLE_LAYER_AMD_SWITCHABLE_GRAPHICS_1"), on = MemoryUtil.memUTF16("1");
            JNI.callPPI(MemoryUtil.memAddress(key), MemoryUtil.memAddress(on), windows.getFunctionAddress("SetEnvironmentVariableW"));
            MemoryUtil.memFree(key);
            MemoryUtil.memFree(on);
        } catch (IOException | RuntimeException | LinkageError e) {
            Graphics.LOG.debug("Couldn't have all graphics cards shown", e);
        }
    }

    private static boolean saving() throws IOException {
        String java = ProcessHandle.current().info().command().orElse(null);
        if (java == null) return false;
        Process ask = new ProcessBuilder("reg", "query", "HKCU\\Software\\Microsoft\\DirectX\\UserGpuPreferences", "/v", java).redirectErrorStream(true).start();
        try (var said = ask.getInputStream()) {
            return new String(said.readAllBytes()).contains("GpuPreference=1;");
        }
    }
}
