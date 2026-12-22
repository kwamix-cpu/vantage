package vantix.mixin.world;

import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.At;
import vantix.world.gen.Farther;

@Mixin(Options.class)
abstract class ViewOptionMixin {
    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 32), slice = @Slice(
            from = @At(value = "CONSTANT", args = "stringValue=options.renderDistance"),
            to = @At(value = "CONSTANT", args = "stringValue=options.simulationDistance")))
    private int vantix$farther(int most) { return Farther.MOST; }
}
