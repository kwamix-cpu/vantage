package vantix.speed.mixin.brain;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemorySlot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.MemoryId;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** What a mob can remember, some fifty things for a villager, in an array, with a note of those that will fade. */
@Mixin(Brain.class)
abstract class BrainMemoryMixin {
    @Shadow @Final private Map<MemoryModuleType<?>, MemorySlot<?>> memories;

    @Unique private MemorySlot<?>[] vantix$slots;
    @Unique private final List<MemorySlot<?>> vantix$fading = new ArrayList<>();

    @Inject(method = "registerMemory", at = @At("RETURN"))
    private void vantix$slot(MemoryModuleType<?> type, CallbackInfo ci) {
        int id = ((MemoryId) type).vantix$id();
        if (vantix$slots == null) vantix$slots = new MemorySlot<?>[Math.max(id + 1, 128)];
        else if (id >= vantix$slots.length) vantix$slots = Arrays.copyOf(vantix$slots, id + 32);
        vantix$slots[id] = memories.get(type);
    }

    @SuppressWarnings("unchecked")
    @WrapMethod(method = "getMemorySlotIfPresent")
    private <T> MemorySlot<T> vantix$find(MemoryModuleType<T> type, Operation<MemorySlot<T>> game) {
        MemorySlot<?>[] s = vantix$slots;
        int id = ((MemoryId) type).vantix$id();
        return s == null || id >= s.length ? null : (MemorySlot<T>) s[id];
    }

    @Inject(method = "setMemoryInternal(Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;Ljava/lang/Object;J)V", at = @At("RETURN"))
    private <U> void vantix$fades(MemoryModuleType<U> type, U value, long time, CallbackInfo ci) {
        int id = ((MemoryId) type).vantix$id();
        MemorySlot<?> s = vantix$slots == null || id >= vantix$slots.length ? null : vantix$slots[id];
        if (s != null && s.canExpire() && !vantix$fading.contains(s)) vantix$fading.add(s);
    }

    @WrapMethod(method = "forgetOutdatedMemories")
    private void vantix$forget(Operation<Void> game) {
        List<MemorySlot<?>> f = vantix$fading;
        for (int i = f.size() - 1; i >= 0; i--) {
            MemorySlot<?> s = f.get(i);
            s.tick();
            if (!s.canExpire()) {
                MemorySlot<?> last = f.removeLast();
                if (last != s) f.set(i, last);
            }
        }
    }
}
