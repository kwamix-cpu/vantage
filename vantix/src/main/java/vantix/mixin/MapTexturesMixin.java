package vantix.mixin;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.MapTextureManager;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.config.Prefs;
import vantix.map.MapSheets;

@Mixin(MapTextureManager.class)
public abstract class MapTexturesMixin {
    @Shadow @Final private Int2ObjectMap<?> maps;
    @Shadow @Final private TextureManager textureManager;

    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void vantix$changed(MapId id, MapItemSavedData data, CallbackInfo ci) {
        MapSheets.changed(id);
        // the game's own texture is only for whoever asked for it
        if (Prefs.Performance.MAP_SHEET.on() && !maps.containsKey(id.id())) ci.cancel();
    }

    @Inject(method = "resetData", at = @At("HEAD"))
    private void vantix$clear(CallbackInfo ci) { MapSheets.clear(textureManager); }
}
