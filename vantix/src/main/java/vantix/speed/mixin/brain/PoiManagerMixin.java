package vantix.speed.mixin.brain;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiSection;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantix.speed.PoiColumns;
import vantix.speed.PoiParts;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Beds, workplaces and bells near a place. Only looks at the parts of the world that have any. */
@Mixin(PoiManager.class)
abstract class PoiManagerMixin {
    @Unique
    private Object[] vantix$column(PoiColumns<Optional<PoiSection>> all, int x, int z) {
        Object[] c = all.column(x, z);
        if (c != null) return c;
        List<PoiSection> parts = new ArrayList<>();
        PoiManagerAccess me = (PoiManagerAccess) this;
        for (int y = me.vantix$height().getMinSectionY(), end = me.vantix$height().getMaxSectionY(); y <= end; y++) {
            Optional<PoiSection> p = me.vantix$load(SectionPos.asLong(x, y, z));
            if (p.isPresent()) parts.add(p.get());
        }
        c = parts.isEmpty() ? PoiColumns.NONE : parts.toArray();
        all.column(x, z, c);
        return c;
    }

    @Unique
    private Stream<PoiRecord> vantix$near(PoiColumns<Optional<PoiSection>> all, Predicate<Holder<PoiType>> kind, BlockPos at, int reach, PoiManager.Occupancy space, boolean round) {
        List<PoiRecord> to = new ArrayList<>();
        int x1 = at.getX() + reach >> 4, z1 = at.getZ() + reach >> 4;
        for (int z = at.getZ() - reach >> 4; z <= z1; z++) {
            for (int x = at.getX() - reach >> 4; x <= x1; x++) {
                for (Object part : vantix$column(all, x, z)) ((PoiParts) part).vantix$add(kind, space, at.getX(), at.getY(), at.getZ(), reach, round, to);
            }
        }
        return to.stream();
    }

    @WrapMethod(method = "getInSquare")
    private Stream<PoiRecord> vantix$square(Predicate<Holder<PoiType>> kind, BlockPos at, int reach, PoiManager.Occupancy space, Operation<Stream<PoiRecord>> game) {
        return ((PoiManagerAccess) this).<PoiSection>vantix$storage() instanceof PoiColumns<Optional<PoiSection>> all ? vantix$near(all, kind, at, reach, space, false) : game.call(kind, at, reach, space);
    }

    @WrapMethod(method = "getInRange")
    private Stream<PoiRecord> vantix$range(Predicate<Holder<PoiType>> kind, BlockPos at, int reach, PoiManager.Occupancy space, Operation<Stream<PoiRecord>> game) {
        return ((PoiManagerAccess) this).<PoiSection>vantix$storage() instanceof PoiColumns<Optional<PoiSection>> all ? vantix$near(all, kind, at, reach, space, true) : game.call(kind, at, reach, space);
    }
}
