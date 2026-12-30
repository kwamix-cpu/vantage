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
 * Motion blur, in five kinds (1.3.14-beta.13), called OV1 to OV5 in the menu: Smooth, Camera, Film, Echo and Speed. Smooth and Echo keep part of the pictures before this one; Camera and Speed smear
 * the picture along the way it moved, so nothing old stays on screen; Film is Camera with a short trail. The ideas come from
 * Natural Motion Blur and, for Smooth, from blending each frame into the next like wavy's Motion Blur does; the shaders and the
 * timing are Vantage's. Everything is worked out from time, not frames, so it looks the same at 60 frames as at 400.
 */
public final class MotionBlur {
    /** How many numbers the shaders are told: four groups of four, in the order of their BlurConfig. */
    public static final int NUMBERS = 16;

    private static final String[][] SHADERS = {{"blur_frames"}, {"blur_camera"}, {"blur_camera", "motion_blur"}, {"blur_echo"}, {"blur_camera"}};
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
            case CAMERA, FILM -> {
                open = strength * 0.0005f * share;
                if (kind == FILM) keep = keep(ms, strength * TRAIL.i() / 100f) * share;
            }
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
        int way = kind == SMOOTH ? 0 : WAY.i();
        // your hand doesn't turn with the world, so Smooth never smears it: it only leaves its own trail
        int hand = kind != SMOOTH ? HAND.on() ? 2 : 0 : HAND_TOO.on() ? 1 : 2;
        if (!(mc.options.getCameraType().isFirstPerson() && !Mc.hudHidden())) hand = 0;
        put(0, first ? 0 : keep, MIDDLE.i() / 100f, hand, empty);
        put(4, way == 1 ? 0 : turning.x * open, way == 2 ? 0 : turning.y * open, way == 0 ? turning.z * open : 0, rush);
        put(8, tall * aspect, tall, kind == SMOOTH ? 2 : SAMPLES[QUALITY.i()], LIMIT.i() / 100f);
        put(12, capture ? 1 : 0, first ? 0 : ECHO_FADE.i() / 100f, aspect, phase = (phase + 0.618034f) % 1);
        return numbers;
    }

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

    /** The share of the last picture to keep. At full strength a picture has faded to a third after 60 ms. */
    static float keep(float tookMs, float strength) { return strength <= 0 ? 0 : (float) Math.exp(-tookMs / (strength * 0.6f)); }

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
