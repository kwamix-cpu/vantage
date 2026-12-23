package vantix.mixin.with.cwb;

import net.minecraft.client.OptionInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(OptionInstance.class)
public interface OptionValueAccessor {
    @Accessor("value") void vantix$value(Object value);
}
