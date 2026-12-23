package vantix.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantix.draw.States;

/** See {@link States}. */
@Mixin(Entity.class)
public abstract class EntityOwnerMixin implements States.Owner {
    @Unique private States.Kept vantix$kept;

    @Override public States.Kept vantix$kept() { return vantix$kept; }

    @Override public void vantix$kept(States.Kept kept) { vantix$kept = kept; }
}
