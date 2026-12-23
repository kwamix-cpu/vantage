package vantix.mixin.world;

import net.minecraft.world.level.levelgen.densityfunction.DensityBufferPool;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantix.world.Notes;

import java.util.ArrayList;
import java.util.List;

/** See {@link Notes}. */
@Mixin(DensityBufferPool.class)
public abstract class NotesKeptMixin implements Notes {
    @Unique private final List<SamplerContext> vantix$holders = new ArrayList<>(4);

    @Override public void vantix$holds(SamplerContext who) { vantix$holders.add(who); }

    @Override public void vantix$back() {
        for (SamplerContext who : vantix$holders) if (who.cacheCells != null) for (SamplerContext.CacheCell cell : who.cacheCells) {
            if (cell.buffer == null) continue;
            cell.buffer.close();
            cell.buffer = null;
            cell.volume = null;
        }
        vantix$holders.clear();
    }
}
