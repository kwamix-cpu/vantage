package vantix.speed;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Leaves out the parts that a mod in the player's own mods folder already does, as both changing the same code would stop
 * the game from starting. The part is the package after "mixin".
 */
public final class SpeedPlugin implements IMixinConfigPlugin {
    private static final Set<String> OFF = Set.of(System.getProperty("vantix.speed.off", "").split(","));

    /** It changes nothing of the game, and the particles need it too (vantix.particle.Clear), whatever else is there. */
    private static final String ALWAYS = "move.StateNotesMixin";

    private String base = "";

    /** The mod that does the same, by part. */
    private static String other(String part) {
        return switch (part) {
            case "net" -> "krypton";
            case "lag" -> "tt20";
            case "many" -> "vmp";
            case "world" -> "servercore";
            default -> "lithium";
        };
    }

    @Override public void onLoad(String mixinPackage) { base = mixinPackage + "."; }

    @Override public boolean shouldApplyMixin(String target, String mixin) {
        String name = mixin.substring(base.length());
        if (name.equals(ALWAYS)) return true;
        int dot = name.indexOf('.');
        String part = dot < 0 ? "" : name.substring(0, dot);
        return !OFF.contains(part) && !OFF.contains(name) && !FabricLoader.getInstance().isModLoaded(other(part));
    }

    @Override public String getRefMapperConfig() { return null; }

    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}

    @Override public List<String> getMixins() { return null; }

    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}

    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
