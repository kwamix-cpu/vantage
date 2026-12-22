package vantix.speed.mixin.many;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Mixin;

/** The game checks at each block it changes that no other thread does so too. That's for finding mistakes in the game. */
@Mixin(PalettedContainer.class)
abstract class ContainerMixin {
    @WrapMethod(method = "acquire")
    private void vantix$in(Operation<Void> game) {}

    @WrapMethod(method = "release")
    private void vantix$out(Operation<Void> game) {}
}
