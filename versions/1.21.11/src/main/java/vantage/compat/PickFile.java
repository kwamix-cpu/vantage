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

    public static void picture(String title, Consumer<Path> done, Consumer<String> failed) {
        Thread t = new Thread(() -> {   // it waits until the window is closed, so not on the game's thread
            try (MemoryStack st = MemoryStack.stackPush()) {
                PointerBuffer kinds = st.pointers(st.UTF8("*.png"), st.UTF8("*.jpg"), st.UTF8("*.jpeg"), st.UTF8("*.gif"));
                String f = TinyFileDialogs.tinyfd_openFileDialog(title, "", kinds, "Pictures", false);
                if (f != null) done.accept(Path.of(f));
            } catch (Throwable e) {
                failed.accept("The file window can't open here. Drop the picture on the game instead.");
            }
        }, "Vantage file window");
        t.setDaemon(true);
        t.start();
    }
}
