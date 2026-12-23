package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import vantix.still.Shaders;

/** The game draws solid models in whatever order its map has them. Here those drawn by the same shader come one after another. */
@Mixin(ModelFeatureRenderer.class)
public abstract class ModelKindsMixin {
    @Unique private static final Comparator<Object> vantix$ORDER =
        Comparator.comparingInt(e -> System.identityHashCode(((RenderType) ((Map.Entry<?, ?>) e).getKey()).pipeline()));

    @WrapOperation(method = "renderBatch", at = @At(value = "INVOKE", target = "Ljava/lang/Iterable;iterator()Ljava/util/Iterator;"))
    private Iterator<Object> vantix$together(Iterable<Object> kinds, Operation<Iterator<Object>> walk) {
        if (!(kinds instanceof Collection<Object> all) || all.size() < 2 || Shaders.there()) return walk.call(kinds);
        List<Object> order = new ArrayList<>(all);
        order.sort(vantix$ORDER);
        return order.iterator();
    }
}
