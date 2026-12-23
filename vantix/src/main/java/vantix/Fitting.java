package vantix;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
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
        // Entity Texture Features keeps things about a mob in what's used again then. The engine has a way for both
        if (name.equals("EntityStateMixin") && FabricLoader.getInstance().isModLoaded("entity_texture_features")) return false;
        // Async Particles draws them in its own way, and none would be left with both
        if (particles && PARTICLES.contains(name)) return false;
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
}
