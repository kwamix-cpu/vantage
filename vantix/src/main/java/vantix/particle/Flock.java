package vantix.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.world.level.Level;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vantix.config.Prefs;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * With a lot of particles, other processor cores move them while the game goes on with the frame. Whatever is left when
 * they're to be drawn, the game does along with them, so it never waits for a core that's busy with something else.
 * Only those of the game's own that keep to themselves are moved this way: one that makes a sound or other particles isn't.
 */
public final class Flock {
    private static final Logger LOG = LoggerFactory.getLogger("Vantix");
    private static final int FEWEST = 400, PIECE = 128;
    private static final int HANDS = Math.clamp(Runtime.getRuntime().availableProcessors() - 2, 0, 4);

    /** On a group of particles. */
    public interface Group {
        void vantix$move(Particle particle);

        /** Takes out those that have ended. */
        void vantix$sweep();
    }

    private static final class Job implements Runnable {
        final Group group;
        final Particle[] all;
        final AtomicInteger next = new AtomicInteger();
        final CountDownLatch pieces;
        volatile Throwable wrong;

        Job(Group group, Particle[] all) {
            this.group = group;
            this.all = all;
            this.pieces = new CountDownLatch((all.length + PIECE - 1) / PIECE);
        }

        @Override public void run() {
            for (int from; (from = next.getAndAdd(PIECE)) < all.length; ) {
                try {
                    for (int i = from, to = Math.min(all.length, from + PIECE); i < to; i++) group.vantix$move(all[i]);
                } catch (Throwable t) {
                    wrong = t;
                } finally {
                    pieces.countDown();
                }
            }
        }
    }

    private static final List<Job> JOBS = new ArrayList<>();
    private static ExecutorService hands;
    private static boolean off;

    private Flock() {}

    /** Has the other cores move these, if they're enough to be worth it. The rest of them have moved when this returns. */
    public static boolean take(Group group, Collection<? extends Particle> particles) {
        if (off || HANDS == 0 || particles.size() < FEWEST || !Prefs.Performance.PARTICLE_CORES.on()) return false;
        List<Particle> quiet = new ArrayList<>(particles.size()), loud = new ArrayList<>();
        for (Particle p : particles) (QUIET.get(p.getClass()) ? quiet : loud).add(p);
        if (quiet.size() < FEWEST) return false;
        if (hands == null) hands = Executors.newFixedThreadPool(HANDS, work -> {
            Thread t = new Thread(work, "Vantix particles");
            t.setDaemon(true);
            return t;
        });
        Job job = new Job(group, quiet.toArray(new Particle[0]));
        JOBS.add(job);
        for (int i = Math.min(HANDS, (int) job.pieces.getCount()); i > 0; i--) hands.execute(job);
        for (Particle p : loud) group.vantix$move(p);
        return true;
    }

    /** Before anything looks at the particles or changes the world. */
    public static void finish() {
        if (JOBS.isEmpty()) return;
        List<Job> jobs = List.copyOf(JOBS);
        JOBS.clear();
        for (Job job : jobs) {
            job.run();
            boolean interrupted = false;
            while (true) {
                try {
                    job.pieces.await();
                    break;
                } catch (InterruptedException e) {
                    interrupted = true;
                }
            }
            if (interrupted) Thread.currentThread().interrupt();
            if (job.wrong != null && !off) {
                off = true;
                LOG.warn("A particle couldn't be moved on another core, so they stay with the game until the next start", job.wrong);
            }
            job.group.vantix$sweep();
        }
    }

    private static final ClassValue<Boolean> QUIET = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> type) {
            try {
                for (Class<?> c = type; c != Particle.class; c = c.getSuperclass()) if (c == null || !c.getName().startsWith("net.minecraft.") || !quiet(c)) return false;
                return true;
            } catch (Exception | LinkageError e) {
                return false;
            }
        }
    };

    private static final Set<String> SHARED = Set.of(Type.getInternalName(ParticleEngine.class), Type.getInternalName(Minecraft.class), Type.getInternalName(Level.class), Type.getInternalName(ClientLevel.class));

    /** Reads the code of a kind of particle: all it may ask the world for is which block is somewhere. */
    private static boolean quiet(Class<?> type) throws Exception {
        ClassNode node = new ClassNode();
        try (InputStream in = type.getClassLoader().getResourceAsStream(type.getName().replace('.', '/') + ".class")) {
            if (in == null) return false;
            new ClassReader(in).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        String block = "L" + Type.getInternalName(net.minecraft.world.level.block.state.BlockState.class) + ";", fluid = "L" + Type.getInternalName(net.minecraft.world.level.material.FluidState.class) + ";";
        for (MethodNode method : node.methods) {
            if (method.name.startsWith("<")) continue;
            for (AbstractInsnNode n : method.instructions) {
                if (n instanceof MethodInsnNode call && SHARED.contains(call.owner) && !call.desc.endsWith(block) && !call.desc.endsWith(fluid)) return false;
                if (n instanceof FieldInsnNode field && SHARED.contains(field.owner) || n.getOpcode() == Opcodes.PUTSTATIC) return false;
            }
        }
        return true;
    }
}
