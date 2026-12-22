package vantix.mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.draw.Corners;

/** For what's drawn twice, such as things that shine. */
@Mixin(targets = "com.mojang.blaze3d.vertex.VertexMultiConsumer$Double")
public abstract class TwoCornersMixin implements Corners {
    @Shadow @Final private VertexConsumer first, second;

    @Override public boolean vantix$ready() { return Corners.takes(first) && Corners.takes(second); }

    @Override public void vantix$add(long from, int corners, int stride, Object format) {
        ((Corners) first).vantix$add(from, corners, stride, format);
        ((Corners) second).vantix$add(from, corners, stride, format);
    }
}
