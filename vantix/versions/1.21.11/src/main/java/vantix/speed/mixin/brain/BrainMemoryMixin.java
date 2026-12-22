package vantix.speed.mixin.brain;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.ExpirableValue;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** What a mob can remember, some fifty things for a villager, found by identity, with a note of those that will fade. */
@Mixin(Brain.class)
abstract class BrainMemoryMixin {
    @Mutable @Shadow @Final private Map<MemoryModuleType<?>, Optional<? extends ExpirableValue<?>>> memories;

    @Shadow public abstract <U> void eraseMemory(MemoryModuleType<U> type);

    /** Null until the first look through all. */
    @Unique private @Nullable List<MemoryModuleType<?>> vantix$fading;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void vantix$quicker(CallbackInfo ci) { memories = new Reference2ObjectOpenHashMap<>(memories); }

    @Inject(method = "setMemoryInternal", at = @At("RETURN"))
    private void vantix$fades(MemoryModuleType<?> type, Optional<? extends ExpirableValue<?>> value, CallbackInfo ci) {
        if (vantix$fading != null && value.isPresent() && value.get().canExpire() && !vantix$fading.contains(type)) vantix$fading.add(type);
    }

    @WrapMethod(method = "forgetOutdatedMemories")
    private void vantix$forget(Operation<Void> game) {
        List<MemoryModuleType<?>> f = vantix$fading;
        if (f == null) {
            game.call();
            f = new ArrayList<>();
            for (Map.Entry<MemoryModuleType<?>, Optional<? extends ExpirableValue<?>>> e : memories.entrySet()) {
                if (e.getValue().isPresent() && e.getValue().get().canExpire()) f.add(e.getKey());
            }
            vantix$fading = f;
            return;
        }
        for (int i = f.size() - 1; i >= 0; i--) {
            MemoryModuleType<?> type = f.get(i);
            Optional<? extends ExpirableValue<?>> value = memories.get(type);
            if (value != null && value.isPresent() && value.get().canExpire()) {
                ExpirableValue<?> v = value.get();
                if (!v.hasExpired()) {
                    v.tick();
                    continue;
                }
                eraseMemory(type);
            }
            MemoryModuleType<?> last = f.removeLast();
            if (last != type) f.set(i, last);
        }
    }
}
