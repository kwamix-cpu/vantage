package vantix.base.mixin.states;

import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMaps;
import net.minecraft.core.component.PatchedDataComponentMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** An item with nothing changed about it any more goes back to the one empty map that all of them share. */
@Mixin(PatchedDataComponentMap.class)
public abstract class EmptyPatchMixin {
    @SuppressWarnings("rawtypes") @Shadow private Reference2ObjectMap patch;
    @Shadow private boolean copyOnWrite;

    @Inject(method = {"applyPatch(Lnet/minecraft/core/component/DataComponentPatch;)V", "restorePatch", "clearPatch"}, at = @At("TAIL"))
    private void vantix$share(CallbackInfo ci) { vantix$share(); }

    @Inject(method = {"set(Lnet/minecraft/core/component/DataComponentType;Ljava/lang/Object;)Ljava/lang/Object;", "remove"}, at = @At("RETURN"))
    private void vantix$shareAfter(CallbackInfoReturnable<Object> ci) { vantix$share(); }

    @Unique
    private void vantix$share() {
        if (copyOnWrite || !patch.isEmpty()) return;
        patch = Reference2ObjectMaps.emptyMap();
        copyOnWrite = true;
    }
}
