package vantix.world;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which parts of the world loading code are used. A part steps back when the player has a mod installed that replaces the
 * same code of the game.
 */
public final class WorldParts implements IMixinConfigPlugin {
    /** Each part: its mixins, and the mods that do the same. */
    private enum Part {
        WORKERS(Set.of("DispatcherMixin", "LateBlocksMixin", "OnePlacerMixin", "PaletteMixin", "StateProviderMixin", "StepMixin", "StructureMixin", "TurnsMixin", "WorkersMixin"), "c2me", "moonrise"),
        TERRAIN(Set.of("BlendMixin", "FillMixin", "ImprovedNoiseMixin", "PerlinNoiseMixin", "PlaceMixin", "SmearedNoiseMixin"), "c2me", "zfastnoise", "noisium"),
        SURFACE(Set.of("SurfaceMixin"), "c2me", "zfastsurface", "zmatcomp"),
        TICKS(Set.of("LongTickMixin"), "c2me", "moonrise"),
        LIGHT(Set.of("BothLightsMixin", "LightEngineMixin", "LightTasksMixin"), "scalablelux", "starlight", "moonrise"),
        VIEW(Set.of("ViewLimitMixin", "ViewOptionMixin", "ViewQueueMixin", "ViewSodiumMixin", "ViewTicketsMixin"), "c2me", "moonrise");

        final Set<String> mixins;
        final boolean on;

        Part(Set<String> mixins, String... others) {
            this.mixins = mixins;
            boolean there = List.of(System.getProperty("vantix.world.off", "").split(",")).contains(name().toLowerCase(java.util.Locale.ROOT));
            for (String id : others) there |= FabricLoader.getInstance().isModLoaded(id);
            on = !there;
        }
    }

    private static final Map<String, Part> PARTS = new java.util.HashMap<>();

    static { for (Part p : Part.values()) for (String m : p.mixins) PARTS.put(m, p); }

    @Override
    public boolean shouldApplyMixin(String target, String mixin) {
        String name = mixin.substring(mixin.lastIndexOf('.') + 1);
        if (name.equals("ViewSodiumMixin") && !FabricLoader.getInstance().isModLoaded("sodium")) return false;
        Part p = PARTS.get(name);
        return p == null || p.on;
    }

    @Override public void onLoad(String mixinPackage) {}

    @Override public String getRefMapperConfig() { return null; }

    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}

    @Override public List<String> getMixins() { return null; }

    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}

    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
