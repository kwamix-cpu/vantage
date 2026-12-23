package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Which system this is doesn't change while the game runs. */
@Mixin(Util.class)
public abstract class PlatformMixin {
    @Unique private static Util.OS vantix$system;

    @WrapMethod(method = "getPlatform")
    private static Util.OS vantix$once(Operation<Util.OS> look) {
        Util.OS system = vantix$system;
        return system != null ? system : (vantix$system = look.call());
    }
}
