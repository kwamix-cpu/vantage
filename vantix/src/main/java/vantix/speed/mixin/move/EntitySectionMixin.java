package vantix.speed.mixin.move;

import net.minecraft.util.ClassInstanceMultiMap;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntitySection;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.speed.Crowd;
import vantix.speed.EntityList;
import vantix.speed.Overrides;
import vantix.speed.SolidCount;

import java.util.List;

@Mixin(EntitySection.class)
abstract class EntitySectionMixin<T extends EntityAccess> implements SolidCount {
    @Shadow @Final private ClassInstanceMultiMap<T> storage;
    @Unique private final int[] vantix$counts = new int[KINDS];
    @Unique private Crowd vantix$world = new Crowd();
    @Unique private long vantix$place;

    @Override public int vantix$count(int kind) { return vantix$counts[kind]; }

    @Override
    public void vantix$join(Crowd world, long place) {
        for (int k = 0; k < KINDS; k++) world.counts[k] += vantix$counts[k];
        vantix$world = world;
        vantix$place = place;
    }

    @Unique
    private void vantix$add(int kind, int n) {
        vantix$counts[kind] += n;
        vantix$world.counts[kind] += n;
        if (n > 0 && kind != SOLID && !vantix$world.parts.isEmpty()) vantix$world.parts.wake(vantix$place);
    }

    @Unique
    private void vantix$add(T entity, int n) {
        if (Overrides.solid(entity)) vantix$add(SOLID, n);
        if (entity instanceof ItemEntity) vantix$add(ITEMS, n);
        if (entity instanceof Container) vantix$add(HOLDERS, n);
    }

    @Inject(method = "add", at = @At("HEAD"))
    private void vantix$added(T entity, CallbackInfo ci) { vantix$add(entity, 1); }

    @Inject(method = "remove", at = @At("RETURN"))
    private void vantix$removed(T entity, CallbackInfoReturnable<Boolean> ci) {
        if (ci.getReturnValueZ()) vantix$add(entity, -1);
    }

    @Override public List<?> vantix$all() { return ((EntityList<?>) storage).vantix$list(); }
}
