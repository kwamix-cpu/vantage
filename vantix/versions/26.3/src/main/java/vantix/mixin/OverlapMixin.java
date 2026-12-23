package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import java.util.RandomAccess;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.ScreenArea;
import org.spongepowered.asm.mixin.Mixin;

/** Everything on the screen is compared with what's there already, thousands of times a frame. Here that's plain numbers, newest first. */
@Mixin(GuiRenderState.class)
public abstract class OverlapMixin {
    @WrapMethod(method = "hasIntersection")
    private boolean vantix$over(ScreenRectangle at, List<? extends ScreenArea> there, Operation<Boolean> walk) {
        if (there == null) return false;
        if (!(there instanceof RandomAccess)) return walk.call(at, there);
        int left = at.left(), top = at.top(), right = at.right(), bottom = at.bottom();
        for (int i = there.size(); i-- > 0; ) {
            ScreenRectangle r = there.get(i).bounds();
            if (r != null && r.left() < right && r.right() > left && r.top() < bottom && r.bottom() > top) return true;
        }
        return false;
    }
}
