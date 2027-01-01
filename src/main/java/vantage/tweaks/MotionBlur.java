package vantage.tweaks;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import vantage.combat.FightTracker;
import vantage.compat.Mc;

import static vantage.config.Extras.Blur.*;

/**
 * Motion blur, in five kinds (1.3.14-beta.13), called OV1 to OV5 in the menu: Smooth, Blend, Even, Echo and Speed. All but Speed
 * keep part of the pictures before this one; Speed smears the picture outward. The ideas come from Natural Motion Blur and, for
 * Blend, from wavy's Motion Blur; the shaders are Vantage's. Blend keeps the same share of the last frame every frame, like that
 * mod; the others are worked out from time, so they look the same at 60 frames as at 400.
 */
public final class MotionBlur {
    /** How many numbers the shaders are told: four groups of four, in the order of their BlurConfig. */
    public static final int NUMBERS = 16;

    private static final String[][] SHADERS = {{"blur_frames"}, {"motion_blur"}, {"blur_even"}, {"blur_echo"}, {"blur_camera"}};
    private static final int[] SAMPLES = {8, 16, 32};
    private static final long BREAK = 250_000_000L;

    private MotionBlur() {}

    private static KeyMapping key;

    // the frame before this one
    private static long last, captured;
    private static int lastKind = -1;
    private static final Quaternionf lastView = new Quaternionf();
    private static Vec3 lastPos = Vec3.ZERO;

    /** How fast the view turns (radians a second, along its own axes) and moves forward (blocks a second), evened out a little. */
    private static final Vector3f turning = new Vector3f();
    private static float forward;

    /** Where the smear of OV1 starts, somewhere else each frame. */
    private static float phase;

    private static final float[] numbers = new float[NUMBERS];

    public static KeyMapping key() { return key; }

    static void init() { key = vantage.Binds.add("Toggle motion blur", "Turns motion blur on or off", -1); }

    static void tick() { while (key.consumeClick()) ENABLED.toggle(); }

    private static boolean wanted() {
        return ENABLED.on() && Mc.screen() == null && !(FIGHTS.on() && FightTracker.active()) && !(ZOOM.on() && Zoom.active())
                && !(LOW_FPS.i() > 0 && Mc.fps() < LOW_FPS.i());
    }

    /** The shaders to run, in order (post_effect/NAME.json). */
    public static String[] shaders() { return SHADERS[KIND.i()]; }

    /**
     * What the shaders need for this frame, or null when there's no blur.
     *
     * @param view  the camera's rotation
     * @param empty the depth where nothing of your hand is drawn
     */
    public static float[] frame(Quaternionf view, float empty) {
        if (!wanted()) {
            last = 0;
            return null;
        }
        int kind = KIND.i();
        long now = System.nanoTime(), took = now - last;
        boolean first = last == 0 || took > BREAK || kind != lastKind;
        Vec3 pos = Mc.cameraPos();
        if (first) {
            turning.zero();
            forward = 0;
            captured = 0;
        } else {
            follow(view, pos, Math.max(1e-4f, took / 1e9f));
        }
        last = now;
        lastKind = kind;
        lastView.set(view);
        lastPos = pos;

        float ms = took / 1e6f, strength = STRENGTH.i();
        float share = kind == SPEED ? 1 : turnShare((float) Math.toDegrees(turning.length()), TURN_FROM.i());
        float keep = 0, rush = 0, open = 0; // open: how long the camera's shutter is, in seconds
        switch (kind) {
            case BLEND -> keep = share(STRENGTH.i(), LONG.on()) * share;
            case SMOOTH -> {
                keep = blend(ms, STRENGTH.i(), LONG.on()) * share;
                // a smear as long as this frame fills the gap to the last picture, so a fast turn doesn't fall apart into copies
                open = Math.min(ms, 20) / 1000 * Math.min(1, strength / 50) * share;
            }
            case ECHO -> keep = strength * 0.007f * share;
            default -> rush = rush(forward, SPEED_FROM.i()) * strength * 0.003f;
        }
        boolean capture = first || now - captured >= ECHO_GAP.i() * 1_000_000L;
        if (capture) captured = now;

        Minecraft mc = Minecraft.getInstance();
        float aspect = mc.getWindow().getWidth() / (float) Math.max(1, mc.getWindow().getHeight());
        float tall = (float) Math.tan(Math.toRadians(Math.max(1, Math.min(170, Zoom.worldFov()))) / 2);
        // your hand doesn't turn with the world, so it's never smeared: it only leaves its own trail
        int hand = kind == ECHO || kind == SPEED ? HAND.on() ? 2 : 0 : HAND_TOO.on() ? 1 : 2;
        if (!(mc.options.getCameraType().isFirstPerson() && !Mc.hudHidden())) hand = 0;
        put(0, first ? 0 : keep, MIDDLE.i() / 100f, hand, empty);
        put(4, turning.x * open, turning.y * open, turning.z * open, rush);
        put(8, tall * aspect, tall, kind == SMOOTH ? 2 : SAMPLES[QUALITY.i()], LIMIT.i() / 100f);
        put(12, capture ? 1 : 0, first ? 0 : ECHO_FADE.i() / 100f, aspect, phase = (phase + 0.618034f) % 1);
        if (kind == EVEN) even(first, ms, share);
        return numbers;
    }

    /**
     * Even: the average of the last few frames, all counting the same. Keeping each of those frames would take more memory and
     * more reading the faster the game runs, so they're gathered into at most four pictures: the one being filled, and three full
     * ones. The oldest one only counts for as much of it as is still wanted.
     */
    private static void even(boolean first, float ms, float share) {
        if (first) {
            pace = 0;
            inside = 0;
            java.util.Arrays.fill(full, 0);
        }
        else pace = pace == 0 ? Math.min(ms, 50) : pace + (Math.min(ms, 50) - pace) * 0.1f;
        float frames = first ? 1 : 1 + (frames(pace, STRENGTH.i()) - 1) * share;
        if (packed) {   // the last frame filled its picture, and the pass has put it away
            full[2] = full[1];
            full[1] = full[0];
            full[0] = inside;
            inside = 0;
        }
        float left = frames - 1;   // besides this one
        numbers[0] = inside;
        numbers[4] = Math.min(inside, left);
        left -= numbers[4];
        for (int i = 0; i < 3; i++) {
            numbers[5 + i] = Math.min(full[i], left);
            left -= numbers[5 + i];
        }
        gathers = inside > 0 || size(frames) > 1 || numbers[2] > 1;
        packed = ++inside >= size(frames);
    }

    /** Whether Even has to blend this frame into the picture it's filling. Otherwise the frame is that picture. */
    public static boolean gathers() { return gathers; }

    /** Whether the picture Even is filling has all its frames with this one. */
    public static boolean packed() { return packed; }

    private static float pace;
    private static int inside;
    private static final int[] full = new int[3];
    private static boolean gathers, packed;

    /**
     * How many frames Even averages: at 50% the ones of the last 60th of a second, which is what one picture on a 60 Hz screen
     * would have seen. At a low frame rate that's not even two, and there would be no blur at all, so it never gets there.
     */
    static float frames(float tookMs, int strength) {
        float part = strength / 50f;
        return Math.max(1 + part, part * 1000 / 60 / Math.max(0.5f, tookMs));
    }

    /** How many frames go in one picture, so that three full ones and a new one always hold enough. */
    static int size(float frames) { return Math.max(1, (int) Math.ceil((frames - 1) / 3)); }

    private static void put(int at, float a, float b, float c, float d) {
        numbers[at] = a;
        numbers[at + 1] = b;
        numbers[at + 2] = c;
        numbers[at + 3] = d;
    }

    private static void follow(Quaternionf view, Vec3 pos, float seconds) {
        Vector3f turn = turn(lastView, view).div(seconds);
        turning.lerp(turn, settle(seconds, 0.015f));   // the mouse moves in little jumps
        Vector3fc ahead = Mc.cameraForward();
        double went = (pos.x - lastPos.x) * ahead.x() + (pos.y - lastPos.y) * ahead.y() + (pos.z - lastPos.z) * ahead.z();
        float speed = (float) (went / seconds);
        if (Math.abs(speed) > 200) speed = 0;          // a teleport isn't running
        forward += (speed - forward) * settle(seconds, 0.1f);
    }

    /** How much of the way to a new value to go in this frame, to settle on it after about {@code over} seconds. */
    static float settle(float seconds, float over) { return 1 - (float) Math.exp(-seconds / over); }

    /** How the picture turned between two views, as an axis along the view's own right, up and back, as long as the angle in radians. */
    static Vector3f turn(Quaternionf from, Quaternionf to) {
        Quaternionf q = new Quaternionf(to).conjugate().mul(from);
        if (q.w < 0) q.set(-q.x, -q.y, -q.z, -q.w);
        Vector3f axis = new Vector3f(q.x, q.y, q.z);
        float sin = axis.length();
        if (sin < 1e-7f) return axis.zero();
        return axis.mul(2 * (float) Math.atan2(sin, q.w) / sin);
    }

    /** Blend's share of the last frame is the strength itself: 50% is half the last frame and half this one. A long fade keeps more. */
    static float share(int strength, boolean slow) {
        double f = Math.min(strength, 99) / 100.0;
        return (float) (slow ? 1 - Math.pow(1 - f, 2.5) : f);
    }

    /**
     * Smooth's share of the last picture. At 180 frames a second it's the strength itself: 50% is half the last picture and half
     * the new one, about as long as real frame blending on a 60 Hz screen. Other frame rates fade just as fast. A long fade takes
     * two and a half times as long.
     */
    static float blend(float tookMs, int strength, boolean slow) {
        return (float) Math.pow(Math.min(strength, 99) / 100.0, tookMs * 0.18 / (slow ? 2.5 : 1));
    }

    /** 0 below the speed you picked (degrees a second), up to 1 at half as fast again; always 1 when none is picked. */
    static float turnShare(float speed, int from) {
        if (from <= 0) return 1;
        float p = Math.max(0, Math.min(1, (speed - from) / (from * 0.5f)));
        return p * p * (3 - 2 * p);
    }

    /** How much the edges rush by: nothing at the speed you picked, all of it 26 blocks a second later. */
    static float rush(float speed, int from) { return (float) Math.sqrt(Math.max(0, Math.min(1, (Math.abs(speed) - from) / 26f))); }
}
