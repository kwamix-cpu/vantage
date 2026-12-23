package vantix.mixin.with.immediatelyfast;

import com.llamalad7.mixinextras.sugar.Local;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayDeque;
import java.util.Set;
import java.util.function.Function;

/** ImmediatelyFast makes a new list for each kind of thing it draws, in every frame. They're used again. */
@Pseudo
@Mixin(targets = "net.raphimc.immediatelyfast.feature.core.BatchableBufferSource", remap = false)
public abstract class SetAgainMixin {
    @Unique private final ArrayDeque<ReferenceLinkedOpenHashSet<Object>> vantix$free = new ArrayDeque<>();

    @ModifyArg(method = {"getBuffer", "method_73477"}, at = @At(value = "INVOKE", target = "Ljava/util/Map;computeIfAbsent(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;"), index = 1, require = 0, remap = false)
    private Function<Object, Object> vantix$take(Function<Object, Object> make) {
        return kind -> {
            var free = vantix$free.poll();
            return free != null ? free : new ReferenceLinkedOpenHashSet<>();
        };
    }

    @SuppressWarnings("unchecked")
    @Inject(method = "drawDirect", at = @At("TAIL"), require = 0, remap = false)
    private void vantix$back(CallbackInfo ci, @Local Set<?> drawn) {
        if (!(drawn instanceof ReferenceLinkedOpenHashSet<?> set) || vantix$free.size() >= 64) return;
        set.clear();
        vantix$free.add((ReferenceLinkedOpenHashSet<Object>) set);
    }
}
