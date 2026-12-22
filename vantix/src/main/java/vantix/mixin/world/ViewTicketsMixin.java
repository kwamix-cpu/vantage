package vantix.mixin.world;

import net.minecraft.server.level.DistanceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import vantix.world.gen.Farther;

/** How far from a player chunks can still be asked for. */
@Mixin(DistanceManager.class)
abstract class ViewTicketsMixin {
    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 32))
    private int vantix$farther(int most) { return Farther.MOST; }
}
