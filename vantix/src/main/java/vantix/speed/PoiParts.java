package vantix.speed;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiType;

import java.util.List;
import java.util.function.Predicate;

public interface PoiParts {
    /** Adds those of the right kind within reach of a place, in the game's order. */
    void vantix$add(Predicate<Holder<PoiType>> kind, PoiManager.Occupancy space, int x, int y, int z, int reach, boolean round, List<PoiRecord> to);
}
