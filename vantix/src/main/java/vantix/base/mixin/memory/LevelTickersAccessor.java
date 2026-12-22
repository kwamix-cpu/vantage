package vantix.base.mixin.memory;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(Level.class)
interface LevelTickersAccessor {
    @Accessor("blockEntityTickers")
    List<TickingBlockEntity> vantix$tickers();
}
