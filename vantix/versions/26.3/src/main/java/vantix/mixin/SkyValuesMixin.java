package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import vantix.config.Looks;

/** The camera asks here for the sky of the place it's in. */
@Mixin(EnvironmentAttributeProbe.class)
public abstract class SkyValuesMixin {
    /** The plains' sky. */
    @Unique private static final Object VANTIX$BLUE = new org.joml.Vector3f(0x78 / 255f, 0xA7 / 255f, 1);

    @ModifyReturnValue(method = "getValue", at = @At("RETURN"))
    private Object vantix$own(Object value, @Local(argsOnly = true) EnvironmentAttribute<?> what) {
        if (what == EnvironmentAttributes.SKY_COLOR && !Looks.Sky.SKY_COLORS.on()) return VANTIX$BLUE;
        if (what == EnvironmentAttributes.CLOUD_HEIGHT && Looks.Sky.CLOUD_HEIGHT_ON.on()) return (float) Looks.Sky.CLOUD_HEIGHT.i();
        return value;
    }
}
