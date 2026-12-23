package vantix.mixin;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Some servers send land and say it's empty. It would stay invisible, so then the blocks are counted. */
@Mixin(LevelChunkSection.class)
public abstract class SectionCountMixin {
    @Shadow private short nonEmptyBlockCount;
    @Shadow @Final private PalettedContainer<BlockState> states;

    @Shadow public abstract void recalcBlockCounts();

    @Inject(method = "read", at = @At("TAIL"))
    private void vantix$count(FriendlyByteBuf from, CallbackInfo ci) {
        if (nonEmptyBlockCount == 0 && states.maybeHas(state -> !state.isAir())) recalcBlockCounts();
    }
}
