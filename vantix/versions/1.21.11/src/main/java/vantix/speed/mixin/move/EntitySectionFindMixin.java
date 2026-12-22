package vantix.speed.mixin.move;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.util.AbortableIterationConsumer.Continuation;
import net.minecraft.util.ClassInstanceMultiMap;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntitySection;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.speed.EntityList;

import java.util.List;

/** Goes through the entities in a box without an iterator. */
@Mixin(EntitySection.class)
abstract class EntitySectionFindMixin<T extends EntityAccess> {
    @Shadow @Final private ClassInstanceMultiMap<T> storage;

    @WrapMethod(method = "getEntities(Lnet/minecraft/world/phys/AABB;Lnet/minecraft/util/AbortableIterationConsumer;)Lnet/minecraft/util/AbortableIterationConsumer$Continuation;")
    private Continuation vantix$in(AABB box, AbortableIterationConsumer<T> to, Operation<Continuation> game) {
        List<T> all = ((EntityList<T>) storage).vantix$list();
        for (int i = 0; i < all.size(); i++) {
            T e = all.get(i);
            if (e.getBoundingBox().intersects(box) && to.accept(e).shouldAbort()) return Continuation.ABORT;
        }
        return Continuation.CONTINUE;
    }

    @WrapMethod(method = "getEntities(Lnet/minecraft/world/level/entity/EntityTypeTest;Lnet/minecraft/world/phys/AABB;Lnet/minecraft/util/AbortableIterationConsumer;)Lnet/minecraft/util/AbortableIterationConsumer$Continuation;")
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
}
