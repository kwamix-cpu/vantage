package vantix;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/** Leaves out the mixins into Sodium when it isn't there. */
public final class Fitting implements IMixinConfigPlugin {
    private static final Set<String> INTO_SODIUM = Set.of("BlockLightMixin", "FogReachMixin", "VideoSettingsMixin", "FlatFogTerrainMixin");
    /** Those that do what Sodium does, for when it isn't. */
    private static final Set<String> INSTEAD = Set.of("FactsMixin", "PackedMixin", "PartMixin", "SectionCompilerMixin", "ResultsMixin", "SectionMeshMixin", "SectionOrderMixin",
            "SectionSortMixin", "GlManyMixin", "VideoScreenMixin", "ChunkDrawMixin", "ChunkPrepareMixin", "ChunkListMixin", "FogEndMixin", "MovingMixin", "MovingStateMixin", "MovingSpriteMixin", "MovingQuadMixin",
            "ParticleSeenMixin", "QuadCornersMixin");
    private static final Set<String> PARTICLES = Set.of("ParticleTickMixin", "ParticleCullMixin", "ParticleSeenMixin", "ParticleTurnMixin", "ParticleDrawsMixin", "ParticleLightMixin", "ParticleListMixin", "QuadCornersMixin");

    private final boolean particles = FabricLoader.getInstance().isModLoaded("asyncparticles");
    private final boolean iris = FabricLoader.getInstance().isModLoaded("iris");
    private final boolean sodium = FabricLoader.getInstance().isModLoaded("sodium");

    @Override public boolean shouldApplyMixin(String target, String mixin) {
        String name = mixin.substring(mixin.lastIndexOf('.') + 1);
        // Async Particles draws them in its own way, and none would be left with both
        if (particles && PARTICLES.contains(name)) return false;
        int with = mixin.indexOf(".with.");
        if (with > 0) {
            String mod = mixin.substring(with + 6, mixin.lastIndexOf('.'));
            if (!FabricLoader.getInstance().isModLoaded(mod) && !FabricLoader.getInstance().isModLoaded(mod.replace('_', '-'))) return false;
        }
        return !(sodium ? INSTEAD.contains(name) : INTO_SODIUM.contains(name) || mixin.contains(".vk.Sodium")) && (iris || !mixin.contains(".vk.Iris"));
    }

    @Override public void onLoad(String mixinPackage) {}

    @Override public String getRefMapperConfig() { return null; }

    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}

    @Override public List<String> getMixins() { return null; }

    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}

    /** The game makes our own graphics card where it would make the one for OpenGL. */
    public static boolean placed;

    /** No mixin can put another kind of thing where a new one is made, so this changes it by hand. */
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {
        if (mixin.endsWith(".PartCallMixin")) for (MethodNode method : node.methods) spareNotes(method);
        if (mixin.endsWith(".FaceKnownMixin")) for (MethodNode method : node.methods) anyBit(method);
        if (mixin.endsWith(".GammaAskedMixin")) for (MethodNode method : node.methods) askFirst(method);
        if (!mixin.endsWith(".OwnDeviceMixin")) return;
        for (MethodNode method : node.methods) for (AbstractInsnNode n : method.instructions.toArray()) {
            if (!(n instanceof MethodInsnNode call) || !call.name.equals("<init>") || !(call.getNext() instanceof FieldInsnNode to) || to.getOpcode() != Opcodes.PUTSTATIC || !to.owner.equals(node.name)
                    || !call.desc.startsWith("(JIZL") || !call.desc.endsWith(";Z)V")) continue;
            for (AbstractInsnNode m = call.getPrevious(); m != null; m = m.getPrevious()) {
                if (!(m instanceof TypeInsnNode made) || made.getOpcode() != Opcodes.NEW || !made.desc.equals(call.owner) || made.getNext().getOpcode() != Opcodes.DUP) continue;
                method.instructions.remove(made.getNext());
                method.instructions.remove(made);
                method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, "vantix/vulkan/Gpu", "device", call.desc.substring(0, call.desc.length() - 1) + to.desc, false));
                placed = true;
                return;
            }
        }
    }

    private static final String NOTE = "org/spongepowered/asm/mixin/injection/callback/CallbackInfo";

    /** See {@link vantix.perf.Call}. A note that's read more than once, or never, stays as it is. */
    private static void spareNotes(MethodNode method) {
        for (AbstractInsnNode n : method.instructions.toArray()) {
            if (!(n instanceof MethodInsnNode made) || !made.owner.equals(NOTE) || !made.name.equals("<init>") || !made.desc.equals("(Ljava/lang/String;Z)V")
                    || !(made.getNext() instanceof VarInsnNode kept) || kept.getOpcode() != Opcodes.ASTORE) continue;
            AbstractInsnNode may = made.getPrevious(), who = may.getPrevious(), twice = who.getPrevious(), fresh = twice.getPrevious();
            if (may.getOpcode() != Opcodes.ICONST_1 || who.getOpcode() != Opcodes.LDC || twice.getOpcode() != Opcodes.DUP || fresh.getOpcode() != Opcodes.NEW) continue;
            MethodInsnNode read = null;
            boolean once = true;
            for (AbstractInsnNode m : method.instructions) {
                if (!(m instanceof MethodInsnNode call) || !call.name.equals("isCancelled") || !(call.getPrevious() instanceof VarInsnNode from) || from.var != kept.var) continue;
                once = read == null;
                read = call;
            }
            if (read == null || !once) continue;
            for (AbstractInsnNode gone : new AbstractInsnNode[]{may, twice, fresh}) method.instructions.remove(gone);
            method.instructions.set(made, new MethodInsnNode(Opcodes.INVOKESTATIC, "vantix/perf/Call", "take", "(Ljava/lang/String;)L" + NOTE + ";", false));
            method.instructions.set(read, new MethodInsnNode(Opcodes.INVOKESTATIC, "vantix/perf/Call", "read", "(L" + NOTE + ";)Z", false));
        }
    }

    /** Gamma Utils is asked about every setting of the game each time one is read, with a new note. Only the brightness is its business. */
    private static void askFirst(MethodNode method) {
        for (AbstractInsnNode n : method.instructions.toArray()) {
            if (!(n instanceof MethodInsnNode call) || !call.name.endsWith("getModValue")) continue;
            AbstractInsnNode note = call, after = call;
            while (note != null && !(note instanceof TypeInsnNode made && made.getOpcode() == Opcodes.NEW)) note = note.getPrevious();
            while (after != null && after.getOpcode() != Opcodes.IFEQ) after = after.getNext();
            if (note == null || after == null) continue;
            method.instructions.insertBefore(note, new VarInsnNode(Opcodes.ALOAD, 0));
            method.instructions.insertBefore(note, new MethodInsnNode(Opcodes.INVOKESTATIC, "vantix/perf/Brightness", "is", "(Ljava/lang/Object;)Z", true));
            method.instructions.insertBefore(note, new JumpInsnNode(Opcodes.IFEQ, ((JumpInsnNode) after).label));
        }
    }

    /**
     * The game notes for each side of a block whether it's hidden, one bit for each, but then asks if what's left of the
     * bits is one, which is only so for the first side. The others were looked at again for every part of a model.
     */
    private static void anyBit(MethodNode method) {
        for (AbstractInsnNode n : method.instructions.toArray()) {
            if (n.getOpcode() != Opcodes.IAND || n.getNext().getOpcode() != Opcodes.ICONST_1 || !(n.getNext().getNext() instanceof JumpInsnNode jump) || jump.getOpcode() != Opcodes.IF_ICMPNE
                    || !(n.getPrevious() instanceof VarInsnNode bit) || !shifted(method, bit.var)) continue;
            method.instructions.remove(n.getNext());
            jump.setOpcode(Opcodes.IFEQ);
        }
    }

    /** Whether this holds a single bit, put there with 1 << side. */
    private static boolean shifted(MethodNode method, int var) {
        for (AbstractInsnNode n : method.instructions)
            if (n instanceof VarInsnNode to && to.getOpcode() == Opcodes.ISTORE && to.var == var && to.getPrevious().getOpcode() == Opcodes.ISHL) return true;
        return false;
    }
}
