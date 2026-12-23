package vantix.terrain;

import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import vantix.vk.Trial;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.locks.LockSupport;

/**
 * Leaves out the sections behind hills and walls. Another thread finds them with {@link Cover} while the game goes on,
 * and what it found is used from the next picture on. That stays right for as long as the camera hasn't moved much,
 * and it's asked for again whenever the camera or the chunks changed. {@link Trial} looks if it helps.
 */
public final class Behind {
    private Behind() {}

    /** There has to be a processor left for it. */
    private static final boolean ABLE = Runtime.getRuntime().availableProcessors() > 2 && !Boolean.getBoolean("vantix.terrain.showHidden");
    private static final float LEAST = 0.05f;
    private static final int IDLE = 0, ASKED = 1, DONE = 2;

    private static final Cover COVER = new Cover();
    private static final Trial TRIAL = new Trial();
    private static Thread thread;
    /** Whoever sets it hands everything else over to the other thread. */
    private static volatile int state = IDLE;

    /** What was asked last: from where, how far the camera may be from there, and its number. */
    private static Vec3 eye = Vec3.ZERO;
    private static float ex, ey, ez, slack;
    private static int asked;

    /** The answer in use. */
    private static Vec3 from = Vec3.ZERO;
    private static float reach;
    private static int answer;
    private static boolean wanted, used;
    /** How far the camera went from one answer to the next lately. */
    private static float pace;

    /** For tests: how many sections were hidden the last time, of how many, and how long it took. */
    public static volatile int hidden, all;
    public static volatile long took;

    static { vantix.memory.Leaving.remember(Behind::forget); }

    /** Called for each picture, before {@link #hides}. True when it answers differently from now on. */
    static boolean frame(Vec3 camera, boolean walls) {
        if (!ABLE) return false;
        boolean news = false;
        if (walls) TRIAL.frame(System.nanoTime());
        else if (wanted) TRIAL.again();
        wanted = walls && TRIAL.on();
        if (state == DONE) {
            state = IDLE;
            pace = Math.max(pace * 0.9f, (float) Math.sqrt(camera.distanceToSqr(eye)));
            from = eye;
            reach = slack;
            answer = asked;
            news = true;
        }
        boolean use = wanted && answer != 0 && camera.distanceToSqr(from) <= reach * reach;
        if (use != used) news = true;
        used = use;
        return news;
    }

    /** Whether nothing of a section can be seen. */
    static boolean hides(Region.Kept section) {
        if (!used) return false;
        Walls w = section.vantix$walls();
        return w != null && ((answer & 1) == 0 ? w.even : w.odd) == answer;
    }

    /** Asks for the next answer, unless one is being worked on or it would be the same again. */
    static void ask(List<RenderSection> sections, Look look, Vec3 camera) {
        if (!wanted || state != IDLE) return;
        int cx = (int) Math.floor(camera.x) >> 4, cy = (int) Math.floor(camera.y) >> 4, cz = (int) Math.floor(camera.z) >> 4;
        COVER.start();
        for (int i = 0, n = sections.size(); i < n; i++) {
            RenderSection s = sections.get(i);
            if (!(s.getSectionMesh() instanceof Region.Kept kept)) continue;
            Walls w = kept.vantix$walls();
            if (w == null || !w.drawn() && w.solid.length == 0 || !look.sees(s)) continue;
            BlockPos at = s.getRenderOrigin();
            COVER.add((at.getX() >> 4) - cx, (at.getY() >> 4) - cy, (at.getZ() >> 4) - cz, w);
        }
        float least = Math.max(LEAST, Math.min(Cover.MOST, pace * 2.5f));
        // standing still, a smaller reach is only worth asking again for when it makes a difference
        if (!COVER.changed() && camera.equals(eye) && slack <= Math.max(LEAST, least * 2)) return;
        eye = camera;
        ex = (float) (camera.x - cx * 16);
        ey = (float) (camera.y - cy * 16);
        ez = (float) (camera.z - cz * 16);
        slack = least;
        asked++;
        if (thread == null) {
            thread = new Thread(Behind::work, "Vantix behind hills");
            thread.setDaemon(true);
            thread.start();
        }
        state = ASKED;
        LockSupport.unpark(thread);
    }

    private static void work() {
        while (true) {
            while (state != ASKED) LockSupport.park(Behind.class);
            long start = System.nanoTime();
            try {
                hidden = COVER.look(ex, ey, ez, slack, asked);
            } catch (RuntimeException e) {
                // without an answer everything is drawn
                org.slf4j.LoggerFactory.getLogger("vantix").error("Couldn't find what's behind hills", e);
                return;
            }
            all = COVER.count;
            took = System.nanoTime() - start;
            state = DONE;
        }
    }

    /** Forgets the world, so that nothing of it is kept. */
    private static void forget() {
        used = false;
        answer = 0;
        if (state != ASKED) COVER.forget();
    }
}
