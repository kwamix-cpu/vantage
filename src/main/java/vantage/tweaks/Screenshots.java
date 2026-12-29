package vantage.tweaks;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import vantage.config.Extras.Shots;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Copy, open and delete buttons under "Saved screenshot" (idea from Screencapper). Nothing is ever uploaded. */
public final class Screenshots {
    private Screenshots() {}

    public static Path folder() { return Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots"); }

    /** Wraps what the game does with its "Saved screenshot as ..." message. */
    public static Consumer<Component> after(Consumer<Component> game) {
        if (Shots.SOUND.on()) vantage.combat.HitSounds.play(8, 1.6f);
        return message -> {
            String name = saved(message);
            if (name == null) {
                game.accept(message);
                return;
            }
            if (Shots.COPY.on()) copy(name, false);
            if (!Shots.BUTTONS.on()) {
                game.accept(message);
                return;
            }
            game.accept(message.copy().append(button(" [Copy]", "/vantage shot copy " + name, ChatFormatting.AQUA))
                    .append(button(" [Folder]", "/vantage shot folder " + name, ChatFormatting.GRAY))
                    .append(button(" [Delete]", "/vantage shot delete " + name, ChatFormatting.RED)));
        };
    }

    private static Component button(String text, String command, ChatFormatting color) {
        return Component.literal(text).withStyle(s -> s.withColor(color).withUnderlined(false).withClickEvent(new ClickEvent.RunCommand(command)));
    }

    /** The file's name in the game's message, or null when it's about something else (an error). */
    private static String saved(Component message) {
        for (Component c : message.toFlatList()) {
            String s = c.getString();
            if (s.endsWith(".png") && Files.exists(folder().resolve(s))) return s;
        }
        return null;
    }

    /** The newest screenshots' names. */
    public static List<String> newest(int most) {
        List<Path> all = new ArrayList<>();
        try (var s = Files.list(folder())) {
            s.filter(p -> p.toString().endsWith(".png")).forEach(all::add);
        } catch (IOException e) {
            return List.of();
        }
        all.sort(java.util.Comparator.comparingLong((Path p) -> p.toFile().lastModified()).reversed());
        return all.stream().limit(most).map(p -> p.getFileName().toString()).toList();
    }

    /** From the chat buttons and the Screenshots page. */
    public static void run(String action, String name) {
        Path file = folder().resolve(name).normalize();
        if (!file.getParent().equals(folder().normalize()) || !name.endsWith(".png")) return;
        switch (action) {
            case "copy" -> copy(name, true);
            case "folder" -> vantage.compat.Mc.openPath(folder());
            case "open" -> vantage.compat.Mc.openPath(file);
            case "delete" -> {
                try {
                    say(Files.deleteIfExists(file) ? "Deleted " + name + "." : "That screenshot is already gone.");
                } catch (IOException e) {
                    say("Couldn't delete it: " + e.getMessage());
                }
            }
            default -> { }
        }
    }

    private static void say(String s) { Minecraft.getInstance().execute(() -> vantage.compat.Mc.chat(Component.literal("\u00a75[Overglow] \u00a7f" + s))); }

    /** Minecraft runs without the desktop's own clipboard for pictures, so the system's tool does it. */
    private static void copy(String name, boolean tell) {
        String file = folder().resolve(name).toAbsolutePath().toString(), os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        ProcessBuilder p;
        if (os.contains("win")) {
            p = new ProcessBuilder("powershell", "-NoProfile", "-STA", "-Command",
                    "Add-Type -AssemblyName System.Windows.Forms,System.Drawing; $i=[System.Drawing.Image]::FromFile($env:VANTAGE_SHOT); "
                            + "[System.Windows.Forms.Clipboard]::SetImage($i); $i.Dispose()");
            p.environment().put("VANTAGE_SHOT", file);
        } else if (os.contains("mac")) {
            p = new ProcessBuilder("osascript", "-e", "on run a", "-e", "set the clipboard to (read (POSIX file (item 1 of a)) as \u00abclass PNGf\u00bb)", "-e", "end run", file);
        } else if (System.getenv("WAYLAND_DISPLAY") != null) {
            p = new ProcessBuilder("wl-copy", "-t", "image/png").redirectInput(new java.io.File(file));
        } else p = new ProcessBuilder("xclip", "-selection", "clipboard", "-t", "image/png", "-i", file);
        Thread t = new Thread(() -> {
            try {
                Process run = p.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
                boolean ok = run.waitFor(15, java.util.concurrent.TimeUnit.SECONDS) && run.exitValue() == 0;
                if (tell || !ok) say(ok ? "Copied. Paste it anywhere." : "Couldn't copy the screenshot.");
            } catch (Exception e) {
                say("Couldn't copy the screenshot: this computer has no tool for it.");
            }
        }, "Vantage copy");
        t.setDaemon(true);
        t.start();
    }
}
