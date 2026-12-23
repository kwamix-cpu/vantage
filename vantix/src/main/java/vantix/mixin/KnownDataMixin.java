package vantix.mixin;

import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Whether a mob crouches, burns, glows or has a name is asked many times a frame, and each time the game looks it up in the mob's list of
 * values. The places in that list never change, so the mob remembers them here and reads the value straight from its place.
 */
@Mixin(Entity.class)
public abstract class KnownDataMixin {
    @Shadow @Final protected static EntityDataAccessor<Byte> DATA_SHARED_FLAGS_ID;
    @Shadow @Final private static EntityDataAccessor<Optional<Component>> DATA_CUSTOM_NAME;
    @Shadow @Final private static EntityDataAccessor<Boolean> DATA_CUSTOM_NAME_VISIBLE;

    @Unique private SynchedEntityData.DataItem<Byte> vantix$flags;
    @Unique private SynchedEntityData.DataItem<Optional<Component>> vantix$name;
    @Unique private SynchedEntityData.DataItem<Boolean> vantix$shown;

    @Redirect(method = "getSharedFlag", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/syncher/SynchedEntityData;get(Lnet/minecraft/network/syncher/EntityDataAccessor;)Ljava/lang/Object;"))
    private Object vantix$flags(SynchedEntityData data, EntityDataAccessor<?> which) {
        if (which != DATA_SHARED_FLAGS_ID) return data.get(which);
        SynchedEntityData.DataItem<Byte> item = vantix$flags;
        if (item == null) item = vantix$flags = data.getItem(DATA_SHARED_FLAGS_ID);
        return item.getValue();
    }

    @Redirect(method = {"getCustomName", "hasCustomName"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/network/syncher/SynchedEntityData;get(Lnet/minecraft/network/syncher/EntityDataAccessor;)Ljava/lang/Object;"))
    private Object vantix$name(SynchedEntityData data, EntityDataAccessor<?> which) {
        if (which != DATA_CUSTOM_NAME) return data.get(which);
        SynchedEntityData.DataItem<Optional<Component>> item = vantix$name;
        if (item == null) item = vantix$name = data.getItem(DATA_CUSTOM_NAME);
        return item.getValue();
    }

    @Redirect(method = "isCustomNameVisible", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/syncher/SynchedEntityData;get(Lnet/minecraft/network/syncher/EntityDataAccessor;)Ljava/lang/Object;"))
    private Object vantix$shown(SynchedEntityData data, EntityDataAccessor<?> which) {
        if (which != DATA_CUSTOM_NAME_VISIBLE) return data.get(which);
        SynchedEntityData.DataItem<Boolean> item = vantix$shown;
        if (item == null) item = vantix$shown = data.getItem(DATA_CUSTOM_NAME_VISIBLE);
        return item.getValue();
    }
}
