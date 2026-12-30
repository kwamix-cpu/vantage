package vantage.compat;

import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.function.Consumer;

/** The computer's own window for picking a file. */
public final class PickFile {
    private PickFile() {}

    /** Asks for a picture. done gets the file (nothing happens when it's closed without one), failed gets words for the person. Both on any thread. */
    public static void picture(Consumer<Path> done, Consumer<String> failed) { picture("Pick a picture for your cape", done, failed); }

    public static void picture(String title, Consumer<Path> done, Consumer<String> failed) { pick(false, done, failed); }

    /** The same with videos in the list. */
    public static void background(String title, Consumer<Path> done, Consumer<String> failed) { pick(true, done, failed); }

    private static void pick(boolean videos, Consumer<Path> done, Consumer<String> failed) {
        var filter = org.lwjgl.sdl.SDL_DialogFileFilter.calloc(1);
        ByteBuffer name = MemoryUtil.memUTF8(videos ? "Pictures and videos" : "Pictures"), kinds = MemoryUtil.memUTF8(videos ? "png;jpg;jpeg;gif;mp4;m4v;mov;webm" : "png;jpg;jpeg;gif");
        filter.get(0).name(name).pattern(kinds);
        var keep = new org.lwjgl.sdl.SDL_DialogFileCallback[1];
        keep[0] = org.lwjgl.sdl.SDL_DialogFileCallback.create((user, files, which) -> {
            try {
                if (files == 0) { failed.accept("The file window can't open here. Drop the picture on the game instead."); return; }
                long first = MemoryUtil.memGetAddress(files);
                if (first != 0) done.accept(Path.of(MemoryUtil.memUTF8(first)));
            } finally {   // after this call is over
                net.minecraft.client.Minecraft.getInstance().schedule(() -> { keep[0].free(); MemoryUtil.memFree(name); MemoryUtil.memFree(kinds); filter.free(); });
            }
        });
        org.lwjgl.sdl.SDLDialog.SDL_ShowOpenFileDialog(keep[0], 0, net.minecraft.client.Minecraft.getInstance().getWindow().handle(), filter, (CharSequence) null, false);
    }
}
