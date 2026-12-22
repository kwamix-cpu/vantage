package vantix.speed.mixin.brain;

import net.minecraft.world.entity.ai.behavior.ShufflingList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.speed.Shuffled;

import java.util.List;

@Mixin(ShufflingList.class)
abstract class ShufflingListMixin<U> implements Shuffled<U> {
    @Shadow @Final protected List<ShufflingList.WeightedEntry<U>> entries;

    @Override public int vantix$size() { return entries.size(); }

    @Override public U vantix$at(int i) { return entries.get(i).getData(); }
}
