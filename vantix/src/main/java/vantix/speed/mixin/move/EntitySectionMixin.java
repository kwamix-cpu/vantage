package vantix.speed.mixin.move;

import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntitySection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.speed.Overrides;
import vantix.speed.SolidCount;

@Mixin(EntitySection.class)
abstract class EntitySectionMixin<T extends EntityAccess> implements SolidCount {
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
}
