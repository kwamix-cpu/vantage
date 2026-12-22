package vantix.speed.mixin.mob;

import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityFluidInteraction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nothing to do for an entity that wasn't in water or lava and has none around it. */
@Mixin(EntityFluidInteraction.class)
abstract class FluidsMixin {
    /** Whether the last look found nothing, so there's nothing to clear. */
    @Unique private boolean vantix$clean;

    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void vantix$dry(Entity who, boolean ignoreCurrent, CallbackInfo ci) {
        boolean clean = vantix$clean;
        vantix$clean = vantix$noFluid(who);
        if (clean && vantix$clean) ci.cancel();
    }

    @Unique
    private static boolean vantix$noFluid(Entity who) {
        AABB box = who.getFluidInteractionBox();
        if (box == null) return true;
        Level level = who.level();
        int y0 = SectionPos.blockToSectionCoord(Mth.floor(box.minY)), y1 = SectionPos.blockToSectionCoord(Mth.ceil(box.maxY) - 1);
        int x1 = SectionPos.blockToSectionCoord(Mth.ceil(box.maxX)), z1 = SectionPos.blockToSectionCoord(Mth.ceil(box.maxZ));
        for (int z = SectionPos.blockToSectionCoord(Mth.floor(box.minZ) - 1); z <= z1; z++) {
            for (int x = SectionPos.blockToSectionCoord(Mth.floor(box.minX) - 1); x <= x1; x++) {
                ChunkAccess chunk = level.getChunk(x, z, ChunkStatus.FULL, false);
                if (chunk == null) return true;
                LevelChunkSection[] parts = chunk.getSections();
                int low = chunk.getMinSectionY();
                for (int y = Math.max(y0 - low, 0), end = Math.min(y1 - low, parts.length - 1); y <= end; y++) {
                    if (parts[y].hasFluid()) return false;
                }
            }
        }
        return true;
    }
}
