package vantix.speed.mixin.move;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.core.SectionPos;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntitySection;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.scores.Team;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.speed.Crowd;
import vantix.speed.SolidCount;
import vantix.speed.SolidEntities;

import java.util.List;

/** Goes straight to the few parts of the world around a box, instead of looking through a sorted list of all of them. */
@Mixin(EntitySectionStorage.class)
abstract class EntityStorageMixin<T extends EntityAccess> implements SolidEntities {
    @Shadow @Final private Long2ObjectMap<EntitySection<T>> sections;
    @Unique private final Crowd vantix$world = new Crowd();

    @Inject(method = "createSection", at = @At("RETURN"))
    private void vantix$count(long key, CallbackInfoReturnable<EntitySection<T>> ci) { ((SolidCount) ci.getReturnValue()).vantix$join(vantix$world, key); }

    @Inject(method = "forEachAccessibleNonEmptySection", at = @At("HEAD"), cancellable = true)
    private void vantix$near(AABB box, AbortableIterationConsumer<EntitySection<T>> to, CallbackInfo ci) {
        int x0 = SectionPos.posToSectionCoord(box.minX - 2.0), x1 = SectionPos.posToSectionCoord(box.maxX + 2.0);
        int y0 = SectionPos.posToSectionCoord(box.minY - 4.0), y1 = SectionPos.posToSectionCoord(box.maxY);
        int z0 = SectionPos.posToSectionCoord(box.minZ - 2.0), z1 = SectionPos.posToSectionCoord(box.maxZ + 2.0);
        if (x1 - x0 > 4 || z1 - z0 > 4 || y1 - y0 > 4) return;
        ci.cancel();
        // the sorted list has 0 and up before the negative ones, for z and then y
        for (int x = x0; x <= x1; x++) {
            for (int zs = 0; zs < 2; zs++) {
                for (int z = zs == 0 ? Math.max(z0, 0) : z0, ze = zs == 0 ? z1 : Math.min(z1, -1); z <= ze; z++) {
                    for (int ys = 0; ys < 2; ys++) {
                        for (int y = ys == 0 ? Math.max(y0, 0) : y0, ye = ys == 0 ? y1 : Math.min(y1, -1); y <= ye; y++) {
                            EntitySection<T> s = sections.get(SectionPos.asLong(x, y, z));
                            if (s != null && !s.isEmpty() && s.getStatus().isAccessible() && to.accept(s).shouldAbort()) return;
                        }
                    }
                }
            }
        }
    }

    @Override
    public boolean vantix$near(AABB box, int kind) {
        if (vantix$world.counts[kind] == 0) return false;
        int x0 = SectionPos.posToSectionCoord(box.minX - 2.0), x1 = SectionPos.posToSectionCoord(box.maxX + 2.0);
        int y0 = SectionPos.posToSectionCoord(box.minY - 4.0), y1 = SectionPos.posToSectionCoord(box.maxY);
        int z0 = SectionPos.posToSectionCoord(box.minZ - 2.0), z1 = SectionPos.posToSectionCoord(box.maxZ + 2.0);
        if (x1 - x0 > 4 || z1 - z0 > 4 || y1 - y0 > 4) return true;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = y0; y <= y1; y++) {
                    EntitySection<T> s = sections.get(SectionPos.asLong(x, y, z));
                    if (s != null && ((SolidCount) s).vantix$count(kind) > 0) return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean vantix$pushable(Entity who, AABB box, List<Entity> to) {
        int x0 = SectionPos.posToSectionCoord(box.minX - 2.0), x1 = SectionPos.posToSectionCoord(box.maxX + 2.0);
        int y0 = SectionPos.posToSectionCoord(box.minY - 4.0), y1 = SectionPos.posToSectionCoord(box.maxY);
        int z0 = SectionPos.posToSectionCoord(box.minZ - 2.0), z1 = SectionPos.posToSectionCoord(box.maxZ + 2.0);
        // not where the game's order isn't simply low to high
        if (x1 - x0 > 4 || z1 - z0 > 4 || y1 - y0 > 4 || z0 < 0 && z1 >= 0 || y0 < 0 && y1 >= 0) return false;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = y0; y <= y1; y++) {
                    EntitySection<T> s = sections.get(SectionPos.asLong(x, y, z));
                    if (s == null || !s.getStatus().isAccessible()) continue;
                    List<?> all = ((SolidCount) s).vantix$all();
                    for (int i = 0, n = all.size(); i < n; i++) {
                        Entity e = (Entity) all.get(i);
                        if (e == who || !e.getBoundingBox().intersects(box) || e.isSpectator() || !e.isPushable()) continue;
                        Team team = e.getTeam();
                        if (team != null) {
                            Team.CollisionRule rule = team.getCollisionRule();
                            if (rule == Team.CollisionRule.NEVER || rule == Team.CollisionRule.PUSH_OTHER_TEAMS) continue;
                        }
                        to.add(e);
                    }
                }
            }
        }
        return true;
    }

    @Override public Crowd vantix$crowd() { return vantix$world; }
}
