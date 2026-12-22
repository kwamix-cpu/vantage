package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MapRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.client.resources.MapTextureManager;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import vantix.config.Prefs;
import vantix.map.MapSheets;

/** Maps are drawn from {@link MapSheets}. */
@Mixin(MapRenderer.class)
public abstract class MapDrawMixin {
    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/MapTextureManager;prepareMapTexture(Lnet/minecraft/world/level/saveddata/maps/MapId;Lnet/minecraft/world/level/saveddata/maps/MapItemSavedData;)Lnet/minecraft/resources/Identifier;"))
    private Identifier vantix$place(MapTextureManager textures, MapId id, MapItemSavedData data, Operation<Identifier> game, @Local(argsOnly = true) MapRenderState state) {
        MapSheets.Place place = Prefs.Performance.MAP_SHEET.on() ? MapSheets.place(Minecraft.getInstance().getTextureManager(), id, data) : null;
        ((MapSheets.Spot) state).vantix$place(place);
        return place != null ? place.sheet : game.call(textures, id, data);
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitCustomGeometry(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;Lnet/minecraft/client/renderer/SubmitNodeCollector$CustomGeometryRenderer;)V"))
    private SubmitNodeCollector.CustomGeometryRenderer vantix$draw(SubmitNodeCollector.CustomGeometryRenderer game, @Local(argsOnly = true) MapRenderState state, @Local(argsOnly = true) int light) {
        MapSheets.Place p = ((MapSheets.Spot) state).vantix$place();
        // a mod may have put a texture of its own there
        if (p == null || state.texture != p.sheet) return game;
        return (pose, to) -> {
            to.addVertex(pose, 0, 128, -0.01F).setColor(-1).setUv(p.u0, p.v1).setLight(light);
            to.addVertex(pose, 128, 128, -0.01F).setColor(-1).setUv(p.u1, p.v1).setLight(light);
            to.addVertex(pose, 128, 0, -0.01F).setColor(-1).setUv(p.u1, p.v0).setLight(light);
            to.addVertex(pose, 0, 0, -0.01F).setColor(-1).setUv(p.u0, p.v0).setLight(light);
        };
    }
}
