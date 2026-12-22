package vantix.mixin.world;

import net.minecraft.world.level.levelgen.NoiseChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.world.terrain.Place;

/** For each block of a chunk the game blends a dozen numbers, most of which nothing asks for. Here only the place is kept, and a number is blended when it's needed. */
@Mixin(NoiseChunk.class)
public abstract class PlaceMixin implements Place.Holder {
    @Shadow @Final private int cellWidth;
    @Shadow @Final private int cellHeight;
    @Shadow private int cellStartBlockX;
    @Shadow private int cellStartBlockY;
    @Shadow private int cellStartBlockZ;
    @Shadow private int inCellX;
    @Shadow private int inCellY;
    @Shadow private int inCellZ;
    @Shadow private long interpolationCounter;
    /** Asked for while the chunk's own fields are still being set. */
    @Unique private Place vantix$place;

    @Override
    public Place vantix$place() {
        Place p = vantix$place;
        if (p == null) {
            vantix$place = p = new Place();
            p.width = cellWidth;
            p.height = cellHeight;
        }
        return p;
    }

    @Override public int vantix$inX() { return inCellX; }

    @Override public int vantix$inY() { return inCellY; }

    @Override public int vantix$inZ() { return inCellZ; }

    @Inject(method = "initializeForFirstCellX", at = @At("HEAD"))
    private void vantix$start(CallbackInfo ci) { vantix$place().started = true; }

    @Inject(method = "stopInterpolation", at = @At("HEAD"))
    private void vantix$stop(CallbackInfo ci) { vantix$place().started = false; }

    @Inject(method = "selectCellYZ", at = @At("HEAD"))
    private void vantix$cell(CallbackInfo ci) {
        Place p = vantix$place();
        p.filling = true;
        p.cell++;
        p.line++;
    }

    @Inject(method = "selectCellYZ", at = @At("RETURN"))
    private void vantix$filled(CallbackInfo ci) { vantix$place().filling = false; }

    /**
     * @author Vantix
     * @reason nothing is blended until it's asked for
     */
    @Overwrite
    public void updateForY(int y, double part) {
        inCellY = y - cellStartBlockY;
        Place p = vantix$place;
        p.y = part;
        p.line++;
    }

    /**
     * @author Vantix
     * @reason nothing is blended until it's asked for
     */
    @Overwrite
    public void updateForX(int x, double part) {
        inCellX = x - cellStartBlockX;
        Place p = vantix$place;
        p.x = part;
        p.line++;
    }

    /**
     * @author Vantix
     * @reason nothing is blended until it's asked for
     */
    @Overwrite
    public void updateForZ(int z, double part) {
        inCellZ = z - cellStartBlockZ;
        interpolationCounter++;
        vantix$place.z = part;
    }
}
