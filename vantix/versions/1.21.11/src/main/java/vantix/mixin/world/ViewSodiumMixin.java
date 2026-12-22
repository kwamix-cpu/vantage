package vantix.mixin.world;

import net.caffeinemc.mods.sodium.client.gui.SodiumConfigBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Slice;
import vantix.world.gen.Farther;

/** Sodium has a limit of its own on this version, and puts anything above it back to 12. */
@Mixin(value = SodiumConfigBuilder.class, remap = false)
abstract class ViewSodiumMixin {
    @ModifyConstant(method = "buildGeneralPage", constant = @Constant(intValue = 32, ordinal = 0), slice = @Slice(
            from = @At(value = "CONSTANT", args = "stringValue=sodium:general.render_distance")), require = 0)
    private int vantix$farther(int most) { return Farther.MOST; }
}
