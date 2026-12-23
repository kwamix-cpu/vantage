package vantix.mixin.with.entityculling;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantix.perf.KnownBox;

@Mixin(BlockEntity.class)
public abstract class KnownBoxMixin implements KnownBox {
    @Unique private @Nullable AABB vantix$box;

    @Override public @Nullable AABB vantix$box() { return vantix$box; }

    @Override public void vantix$box(AABB box) { vantix$box = box; }
}
