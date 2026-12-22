package vantix.base.mixin.memory;

import net.minecraft.client.model.geom.builders.CubeDeformation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(CubeDeformation.class)
interface CubeGrowAccessor {
    @Accessor("growX")
    float vantix$x();

    @Accessor("growY")
    float vantix$y();

    @Accessor("growZ")
    float vantix$z();
}
