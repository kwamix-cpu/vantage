package vantix.mixin;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** How far away a block, item or text display is seen, read like in {@link KnownDataMixin}: some servers have thousands of them. */
@Mixin(Display.class)
public abstract class KnownRangeMixin {
    @Shadow @Final private static EntityDataAccessor<Float> DATA_VIEW_RANGE_ID;

    @Unique private SynchedEntityData.DataItem<Float> vantix$range;

    @Redirect(method = "getViewRange", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/syncher/SynchedEntityData;get(Lnet/minecraft/network/syncher/EntityDataAccessor;)Ljava/lang/Object;"))
    private Object vantix$range(SynchedEntityData data, EntityDataAccessor<?> which) {
        if (which != DATA_VIEW_RANGE_ID) return data.get(which);
        SynchedEntityData.DataItem<Float> item = vantix$range;
        if (item == null) item = vantix$range = data.getItem(DATA_VIEW_RANGE_ID);
        return item.getValue();
    }
}
