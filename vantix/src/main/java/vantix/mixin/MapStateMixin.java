package vantix.mixin;

import net.minecraft.client.renderer.state.MapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantix.map.MapSheets;

@Mixin(MapRenderState.class)
public abstract class MapStateMixin implements MapSheets.Spot {
    @Unique private MapSheets.Place vantix$place;

    @Override public void vantix$place(MapSheets.Place place) { vantix$place = place; }
    @Override public MapSheets.Place vantix$place() { return vantix$place; }
}
