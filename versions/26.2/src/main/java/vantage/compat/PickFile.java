package vantage.compat;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.nio.file.Path;
import java.util.function.Consumer;

/** The computer's own window for picking a file. */
public final class PickFile {
    private PickFile() {}

    /** Asks for a picture. done gets the file (nothing happens when it's closed without one), failed gets words for the person. Both on any thread. */
    public static void picture(Consumer<Path> done, Consumer<String> failed) { picture("Pick a picture for your cape", done, failed); }

    public static void picture(String title, Consumer<Path> done, Consumer<String> failed) { pick(title, false, done, failed); }

    /** The same with videos in the list. */
    public static void background(String title, Consumer<Path> done, Consumer<String> failed) { pick(title, true, done, failed); }

    private static void pick(String title, boolean videos, Consumer<Path> done, Consumer<String> failed) {
        Thread t = new Thread(() -> {   // it waits until the window is closed, so not on the game's thread
            try (MemoryStack st = MemoryStack.stackPush()) {
                String[] ends = videos ? new String[]{"*.png", "*.jpg", "*.jpeg", "*.gif", "*.mp4", "*.m4v", "*.mov", "*.webm"} : new String[]{"*.png", "*.jpg", "*.jpeg", "*.gif"};
                PointerBuffer kinds = st.mallocPointer(ends.length);
                for (String e : ends) kinds.put(st.UTF8(e));
                kinds.flip();
                String f = TinyFileDialogs.tinyfd_openFileDialog(title, "", kinds, videos ? "Pictures and videos" : "Pictures", false);
                if (f != null) done.accept(Path.of(f));
            } catch (Throwable e) {
                failed.accept("The file window can't open here. Drop the picture on the game instead.");
            }
        }, "Vantage file window");
        t.setDaemon(true);
        t.start();
    }
}
