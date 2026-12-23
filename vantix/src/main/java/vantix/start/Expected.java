package vantix.start;

/** Remembers whether the game last used Vulkan or OpenGL and what was asked for since, to tell when it isn't that. */
public final class Expected {
    private Expected() {}

    private static final String KEY = "expected", SHADERS = "vulkan for shaders";
    private static boolean shaders;

    /** Something the player should know: what's used now isn't what they had or asked for. */
    static boolean news;
    /** They turned Vulkan on because of the shaders, so now they're to see if those work. */
    static boolean forShaders;

    /** Vulkan is about to be turned on to use it with shaders. */
    static void shaders() { shaders = true; }

    static void asked(String api) {
        news = false;
        Graphics.put(KEY, !api.equals("vulkan") ? "opengl" : shaders ? SHADERS : api);
        shaders = false;
    }

    /** The game has loaded, with this. */
    static void now(boolean vulkan) {
        // it's back to the other one the next time
        if (Graphics.without && !Graphics.failed()) return;
        String is = vulkan ? "vulkan" : "opengl", was = Graphics.get(KEY);
        forShaders = vulkan && was.equals(SHADERS);
        news = was.isEmpty() ? Graphics.changed : !was.equals(is);
        // told or not, it isn't news again the next time
        Graphics.put(KEY, is);
    }
}
