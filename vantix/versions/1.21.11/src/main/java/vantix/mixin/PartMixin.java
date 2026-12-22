package vantix.mixin;

import net.minecraft.client.renderer.block.model.SimpleModelWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantix.terrain.Part;

@Mixin(SimpleModelWrapper.class)
public abstract class PartMixin implements Part.Keeper {
    @Unique private volatile Part vantix$part;

    @Override public Part vantix$part() { return vantix$part; }

    @Override public void vantix$part(Part part) { vantix$part = part; }
}
