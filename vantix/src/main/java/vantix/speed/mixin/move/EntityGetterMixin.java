package vantix.speed.mixin.move;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.level.entity.LevelEntityGetterAdapter;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.speed.Crowd;
import vantix.speed.SolidEntities;

import java.util.List;

@Mixin(LevelEntityGetterAdapter.class)
abstract class EntityGetterMixin<T extends EntityAccess> implements SolidEntities {
    @Shadow @Final private EntitySectionStorage<T> sectionStorage;

    @Override public boolean vantix$near(AABB box, int kind) { return ((SolidEntities) sectionStorage).vantix$near(box, kind); }

    @Override public boolean vantix$pushable(Entity who, AABB box, List<Entity> to) { return ((SolidEntities) sectionStorage).vantix$pushable(who, box, to); }

    @Override public Crowd vantix$crowd() { return ((SolidEntities) sectionStorage).vantix$crowd(); }
}
