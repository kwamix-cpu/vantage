package vantix.speed.mixin.move;

import net.minecraft.core.BlockPos;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.entity.LevelEntityGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.speed.Cells;
import vantix.speed.Crowd;
import vantix.speed.Moves;
import vantix.speed.Overrides;
import vantix.speed.Nearby;
import vantix.speed.SolidCount;
import vantix.speed.SolidEntities;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Mixin(Level.class)
abstract class LevelMixin implements LevelAccessor, Nearby {
    @Shadow protected abstract Collection<EnderDragonPart> dragonParts();

    @Shadow protected abstract LevelEntityGetter<Entity> getEntities();

    /** Only boats, shulkers and a few more can be bumped into, and mostly there's none around. */
    @Override
    public List<VoxelShape> getEntityCollisions(@Nullable Entity who, AABB area) {
        if (area.getSize() < 1.0E-7) return List.of();
        if ((who == null || !Overrides.picky(who)) && getEntities() instanceof SolidEntities s && !s.vantix$near(area, SolidCount.SOLID)) return List.of();
        return LevelAccessor.super.getEntityCollisions(who, area);
    }

    @Override
    public Optional<BlockPos> findSupportingBlock(Entity who, AABB area) {
        Cells cells = Cells.of(this, CollisionContext.of(who), area);
        return cells == null ? LevelAccessor.super.findSupportingBlock(who, area) : Moves.support(cells, who.position());
    }

    @WrapMethod(method = "getPushableEntities")
    private List<Entity> vantix$pushable(Entity who, AABB box, Operation<List<Entity>> game) {
        if (!isClientSide() && who.getTeam() == null && dragonParts().isEmpty() && getEntities() instanceof SolidEntities s) {
            List<Entity> to = new ArrayList<>();
            if (s.vantix$pushable(who, box, to)) return to;
        }
        return game.call(who, box);
    }

    @Override public boolean vantix$any(AABB box, int kind) { return !(getEntities() instanceof SolidEntities s) || s.vantix$near(box, kind); }

    @Override public Crowd vantix$crowd() { return ((SolidEntities) getEntities()).vantix$crowd(); }
}
