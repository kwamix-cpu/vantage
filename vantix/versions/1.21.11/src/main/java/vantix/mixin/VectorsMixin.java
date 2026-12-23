package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.google.common.collect.Interner;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Corners of models that are the same are kept once. Asking for each took a lock over the whole list, and models load on many threads. */
@Mixin(targets = "net.minecraft.client.resources.model.ModelBakery$PartCacheImpl")
public abstract class VectorsMixin {
    @Unique private final Map<Object, Object> vantix$known = new ConcurrentHashMap<>();

    @WrapOperation(method = "vector", at = @At(value = "INVOKE", target = "Lcom/google/common/collect/Interner;intern(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object vantix$once(Interner<Object> all, Object v, Operation<Object> find) {
        if (v.getClass() != Vector3f.class) return find.call(all, v);
        Object known = vantix$known.putIfAbsent(v, v);
        return known != null ? known : v;
    }
}
