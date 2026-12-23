package vantix.draw;

/** Something to draw that may glow. */
public interface GlowDraw {
    /** It's seen the way things are drawn now. */
    void vantix$from();

    void vantix$glows();
}
