package vantix.text;

/**
 * How much room is left on a sheet of letters. The game goes through every piece of a sheet for each new letter, though
 * most are full. A piece only ever gets fuller, so a letter at least as big as one that didn't fit won't fit either.
 */
public interface Space {
    /** No free place in here is wider or higher than this. */
    int vantix$wide();
    int vantix$high();

    /** The room in one piece. */
    final class Left {
        public int wide, high;
        private int badWide = Integer.MAX_VALUE, badHigh = Integer.MAX_VALUE;

        public Left(int wide, int high) {
            this.wide = wide;
            this.high = high;
        }

        public boolean fits(int w, int h) { return w <= wide && h <= high && (w < badWide || h < badHigh); }

        public void failed(int w, int h) {
            if (w <= badWide && h <= badHigh || (long) w + h < (long) badWide + badHigh) {
                badWide = w;
                badHigh = h;
            }
        }

        public void halves(Space a, Space b) {
            wide = Math.max(a.vantix$wide(), b.vantix$wide());
            high = Math.max(a.vantix$high(), b.vantix$high());
        }
    }
}
