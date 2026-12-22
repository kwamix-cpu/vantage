package vantix.speed.mixin.look;

import net.minecraft.tags.TagKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.speed.TagNotes;

@Mixin(TagKey.class)
abstract class TagKeyMixin implements TagNotes {
    @Unique private boolean vantix$one;

    @Override public boolean vantix$one() { return vantix$one; }

    @Inject(method = "create", at = @At("RETURN"))
    private static void vantix$kept(CallbackInfoReturnable<TagKey<?>> ci) { ((TagKeyMixin) (Object) ci.getReturnValue()).vantix$one = true; }
}
