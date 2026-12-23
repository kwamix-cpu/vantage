package vantix.particle;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.QuadParticleGroup;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.util.Util;
import vantix.terrain.Seen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thousands of particles are got ready for drawing by several threads. The game's thread takes shares itself until none
 * are left, so it never waits for a thread that is busy with something else. Handing them out takes time too, so both
 * ways are timed and the faster one is used.
 */
public final class Shares {
    private static final int SHARE = 768, WORTH_IT = 2048;
    private static final int HELP = Math.min(Runtime.getRuntime().availableProcessors() - 2, 6);
    /** Iris numbers particles while they are got ready. */
    private static final boolean ALONE = HELP < 1 || FabricLoader.getInstance().isModLoaded("iris");
    /** Particles of other mods may not be ready for this. */
    private static final ClassValue<Boolean> OF_THE_GAME = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> kind) { return kind.getName().startsWith("net.minecraft."); }
    };
    /** Being used for a share, whose particles aren't divided again. */
    private static final ThreadLocal<Boolean> BUSY = new ThreadLocal<>();

    private final QuadParticleGroup all;
    private final ParticleRenderType kind;
    private final List<QuadParticleGroup> parts = new ArrayList<>();
    /** How long a particle took each way, and when the slower way is tried again. */
    private float alone, shared;
    private int turn;

    /** Whether it's worth it this time. */
    public boolean now() { return ++turn % 64 < 4 ? turn % 64 < 2 : shared < alone; }

    public void took(boolean together, long time) {
        float each = (float) time / all.particles.size();
        if (together) shared = shared == 0 ? each : shared * 0.8F + each * 0.2F;
        else alone = alone == 0 ? each : alone * 0.8F + each * 0.2F;
    }

    public Shares(QuadParticleGroup all, ParticleRenderType kind) {
        this.all = all;
        this.kind = kind;
    }

    public static boolean worthIt(QuadParticleGroup group) {
        if (ALONE || group.particles.size() < WORTH_IT || BUSY.get() != null) return false;
        Class<?> last = null;
        for (SingleQuadParticle p : group.particles) {
            if (p.getClass() == last) continue;
            last = p.getClass();
            if (!OF_THE_GAME.get(last)) return false;
        }
        return true;
    }

    private static final class Round {
        final AtomicInteger next = new AtomicInteger(), done = new AtomicInteger();
        volatile Throwable wrong;
    }

    public QuadParticleRenderState extract(Frustum view, Camera camera, float partial) {
        int n = (all.particles.size() + SHARE - 1) / SHARE, i = 0;
        while (parts.size() < n) parts.add(new QuadParticleGroup(all.engine, kind));
        for (SingleQuadParticle p : all.particles) parts.get(i++ / SHARE).particles.add(p);
        Round round = new Round();
        Seen.prepare();
        Runnable work = () -> {
            BUSY.set(true);
            try {
                for (int k; (k = round.next.getAndIncrement()) < n; ) {
                    try {
                        parts.get(k).extractRenderState(view, camera, partial);
                    } catch (Throwable t) {
                        round.wrong = t;
                    } finally {
                        round.done.incrementAndGet();
                    }
                }
            } finally {
                BUSY.remove();
            }
        };
        for (int k = 1; k < Math.min(n, HELP + 1); k++) Util.backgroundExecutor().execute(work);
        work.run();
        while (round.done.get() < n) Thread.onSpinWait();
        for (int k = 0; k < n; k++) {
            QuadParticleGroup part = parts.get(k);
            part.particles.clear();
            if (round.wrong == null) add(part.particleTypeRenderState, all.particleTypeRenderState);
            part.particleTypeRenderState.clear();
        }
        if (round.wrong instanceof RuntimeException e) throw e;
        if (round.wrong instanceof Error e) throw e;
        return all.particleTypeRenderState;
    }

    private static void add(QuadParticleRenderState from, QuadParticleRenderState to) {
        for (Map.Entry<SingleQuadParticle.Layer, QuadParticleRenderState.Storage> e : from.particles.entrySet()) {
            QuadParticleRenderState.Storage a = e.getValue();
            int n = a.currentParticleIndex;
            if (n == 0) continue;
            QuadParticleRenderState.Storage b = to.particles.computeIfAbsent(e.getKey(), k -> new QuadParticleRenderState.Storage());
            int at = b.currentParticleIndex;
            while (b.capacity < at + n) b.grow();
            System.arraycopy(a.floatValues, 0, b.floatValues, at * 12, n * 12);
            System.arraycopy(a.intValues, 0, b.intValues, at * 2, n * 2);
            b.currentParticleIndex = at + n;
        }
        to.particleCount += from.particleCount;
    }
}
