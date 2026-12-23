package vantix;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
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
    private final boolean sodium = FabricLoader.getInstance().isModLoaded("sodium");

    @Override public boolean shouldApplyMixin(String target, String mixin) {
        String name = mixin.substring(mixin.lastIndexOf('.') + 1);
        // Entity Texture Features keeps things about a mob in what's used again then. The engine has a way for both
        if (name.equals("EntityStateMixin") && FabricLoader.getInstance().isModLoaded("entity_texture_features")) return false;
        return !(sodium ? INSTEAD.contains(name) : INTO_SODIUM.contains(name) || mixin.contains(".vk.Sodium"));
    }

    @Override public void onLoad(String mixinPackage) {}

    @Override public String getRefMapperConfig() { return null; }

    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}

    @Override public List<String> getMixins() { return null; }

    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}

    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
