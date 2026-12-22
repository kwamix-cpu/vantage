package vantix.speed.mixin.mob;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import it.unimi.dsi.fastutil.objects.Object2DoubleMap;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import vantix.speed.SectionNotes;

/** Nothing to do for an entity that has no water or lava around it. */
@Mixin(Entity.class)
abstract class FluidsMixin {
    @Shadow protected Object2DoubleMap<TagKey<Fluid>> fluidHeight;

    @WrapMethod(method = "updateFluidHeightAndDoFluidPushing")
    private boolean vantix$dry(TagKey<Fluid> kind, double push, Operation<Boolean> game) {
        if (!vantix$noFluid()) return game.call(kind, push);
        fluidHeight.put(kind, 0);
        return false;
    }

    @Unique
    private boolean vantix$noFluid() {
        Entity me = (Entity) (Object) this;
        Level level = me.level();
        AABB box = me.getBoundingBox();
        // the game looks a block further to see whether it's all loaded, and does its own thing when not
        int x0 = Mth.floor(box.minX) - 1 >> 4, x1 = Mth.ceil(box.maxX) + 1 >> 4, z1 = Mth.ceil(box.maxZ) + 1 >> 4;
        int y0 = Mth.floor(box.minY) >> 4, y1 = Mth.ceil(box.maxY) >> 4;
        for (int z = Mth.floor(box.minZ) - 1 >> 4; z <= z1; z++) {
            for (int x = x0; x <= x1; x++) {
                ChunkAccess chunk = level.getChunk(x, z, ChunkStatus.FULL, false);
                if (chunk == null) return false;
                LevelChunkSection[] parts = chunk.getSections();
                int low = chunk.getMinSectionY();
                for (int y = Math.max(y0 - low, 0), end = Math.min(y1 - low, parts.length - 1); y <= end; y++) {
                    if (!parts[y].hasOnlyAir() && ((SectionNotes) parts[y]).vantix$wet()) return false;
                }
            }
        }
        return true;
    }
}
