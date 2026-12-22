package vantix.speed.mixin.brain;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.PoiCompetitorScan;
import net.minecraft.world.entity.ai.behavior.declarative.BehaviorBuilder;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

/** Every villager checks each tick if another one nearby has the same workplace. */
@Mixin(PoiCompetitorScan.class)
abstract class PoiCompetitorMixin {
    @Shadow
    private static Villager selectWinner(Villager first, Villager second) { throw new AssertionError(); }

    @Shadow
    private static boolean competesForSameJobsite(GlobalPos pos, Holder<PoiType> type, Villager other) { throw new AssertionError(); }

    @WrapMethod(method = "create")
    private static BehaviorControl<Villager> vantix$create(Operation<BehaviorControl<Villager>> game) {
        return BehaviorBuilder.create(i -> i.group(i.present(MemoryModuleType.JOB_SITE), i.present(MemoryModuleType.NEAREST_LIVING_ENTITIES))
                .apply(i, (job, near) -> (level, body, time) -> {
                    GlobalPos pos = i.get(job);
                    List<LivingEntity> others = i.get(near);
                    Holder<PoiType> type = null;
                    Villager best = body;
                    for (int k = 0; k < others.size(); k++) {
                        if (!(others.get(k) instanceof Villager v) || v == body || !v.isAlive()) continue;
                        if (type == null && (type = level.getPoiManager().getType(pos.pos()).orElse(null)) == null) return true;
                        if (competesForSameJobsite(pos, type, v)) best = selectWinner(best, v);
                    }
                    return true;
                }));
    }
}
