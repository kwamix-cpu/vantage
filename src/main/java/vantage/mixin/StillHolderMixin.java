package vantage.mixin;

import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantage.vantix.Still;

/** Room on every block entity for the Vantix buffer it is in. */
@Mixin(BlockEntity.class)
public abstract class StillHolderMixin implements Still.Holder {
    @Unique private Still.@Nullable Mesh vantage$mesh;

    @Override public Still.@Nullable Mesh vantage$mesh() { return vantage$mesh; }
    @Override public void vantage$mesh(Still.@Nullable Mesh mesh) { vantage$mesh = mesh; }
}
