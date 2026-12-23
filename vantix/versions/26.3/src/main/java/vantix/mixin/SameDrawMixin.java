package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.objects.Object2IntOpenCustomHashMap;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import vantix.draw.SameDraw;

import java.util.List;

/** See {@link SameDraw}. */
@Mixin(targets = "net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer$Group")
public abstract class SameDrawMixin {
    /** Where each kind of draw is in the list, once there are too many to look at one by one. */
    @Unique private Object2IntOpenCustomHashMap<PreparedRenderType> vantix$places;

    @WrapOperation(method = "getOrAddDraw", at = @At(value = "INVOKE", target = "Ljava/util/List;indexOf(Ljava/lang/Object;)I"))
    private int vantix$find(List<PreparedRenderType> list, Object wanted, Operation<Integer> walk) {
        PreparedRenderType w = (PreparedRenderType) wanted;
        if (vantix$places != null) return vantix$places.getInt(w);
        for (int i = list.size() - 1; i >= 0; i--) if (SameDraw.same(list.get(i), w)) return i;
        return -1;
    }

    @WrapOperation(method = "getOrAddDraw", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z", ordinal = 1))
    private boolean vantix$added(List<PreparedRenderType> list, Object type, Operation<Boolean> add) {
        boolean done = add.call(list, type);
        int n = list.size();
        if (vantix$places != null) {
            vantix$places.putIfAbsent((PreparedRenderType) type, n - 1);
        } else if (n > SameDraw.FEW) {
            vantix$places = new Object2IntOpenCustomHashMap<>(n * 2, SameDraw.KEYS);
            vantix$places.defaultReturnValue(-1);
            for (int i = 0; i < n; i++) vantix$places.putIfAbsent(list.get(i), i);
        }
        return done;
    }
}
