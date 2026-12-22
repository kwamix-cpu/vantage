package vantix.speed.mixin.move;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.util.ClassInstanceMultiMap;
import net.minecraft.util.Continuation;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntitySection;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.speed.EntityList;
import vantix.speed.Overrides;
import vantix.speed.SolidCount;

import java.util.List;

@Mixin(EntitySection.class)
abstract class EntitySectionMixin<T extends EntityAccess> implements SolidCount {
    @Shadow @Final private ClassInstanceMultiMap<T> storage;
    @Unique private int vantix$solid;
    /** How many there are in the whole world, in a place all its parts share. */
    @Unique private int[] vantix$all = new int[1];

    @Override public int vantix$solids() { return vantix$solid; }

    @Override public void vantix$countIn(int[] all) {
        all[0] += vantix$solid;
        vantix$all = all;
    }

    @Inject(method = "add", at = @At("HEAD"))
    private void vantix$added(T entity, CallbackInfo ci) {
        if (Overrides.solid(entity)) {
            vantix$solid++;
            vantix$all[0]++;
        }
    }

    @Inject(method = "remove", at = @At("RETURN"))
    private void vantix$removed(T entity, CallbackInfoReturnable<Boolean> ci) {
        if (ci.getReturnValueZ() && Overrides.solid(entity)) {
            vantix$solid--;
            vantix$all[0]--;
        }
    }

    @WrapMethod(method = "getEntities(Lnet/minecraft/world/phys/AABB;Lnet/minecraft/util/AbortableIterationConsumer;)Lnet/minecraft/util/Continuation;")
    private Continuation vantix$in(AABB box, AbortableIterationConsumer<T> to, Operation<Continuation> game) {
        List<T> all = ((EntityList<T>) storage).vantix$list();
        for (int i = 0; i < all.size(); i++) {
            T e = all.get(i);
            if (e.getBoundingBox().intersects(box) && to.accept(e).shouldAbort()) return Continuation.ABORT;
        }
        return Continuation.CONTINUE;
    }

    @WrapMethod(method = "getEntities(Lnet/minecraft/world/level/entity/EntityTypeTest;Lnet/minecraft/world/phys/AABB;Lnet/minecraft/util/AbortableIterationConsumer;)Lnet/minecraft/util/Continuation;")
    private <U extends T> Continuation vantix$in(EntityTypeTest<T, U> type, AABB box, AbortableIterationConsumer<? super U> to, Operation<Continuation> game) {
        List<T> all = ((EntityList<T>) storage).vantix$list(type.getBaseClass());
        for (int i = 0; i < all.size(); i++) {
            T e = all.get(i);
            if (!e.getBoundingBox().intersects(box)) continue;
            U one = type.tryCast(e);
            if (one != null && to.accept(one).shouldAbort()) return Continuation.ABORT;
        }
        return Continuation.CONTINUE;
    }

    @Override public List<?> vantix$all() { return ((EntityList<?>) storage).vantix$list(); }
}
