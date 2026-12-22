package vantix.speed.mixin.brain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiSection;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.speed.PoiParts;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

@Mixin(PoiSection.class)
abstract class PoiSectionMixin implements PoiParts {
    @Shadow @Final private Map<Holder<PoiType>, Set<PoiRecord>> byType;

    @Override
    public void vantix$add(Predicate<Holder<PoiType>> kind, PoiManager.Occupancy space, int x, int y, int z, int reach, boolean round, List<PoiRecord> to) {
        for (Map.Entry<Holder<PoiType>, Set<PoiRecord>> e : byType.entrySet()) {
            if (e.getValue().isEmpty() || !kind.test(e.getKey())) continue;
            for (PoiRecord r : e.getValue()) {
                BlockPos p = r.getPos();
                int dx = p.getX() - x, dz = p.getZ() - z;
                if (Math.abs(dx) > reach || Math.abs(dz) > reach) continue;
                if (round) {
                    double dy = p.getY() - y;
                    if ((double) dx * dx + dy * dy + (double) dz * dz > reach * reach) continue;
                }
                if (space.getTest().test(r)) to.add(r);
            }
        }
    }
}
