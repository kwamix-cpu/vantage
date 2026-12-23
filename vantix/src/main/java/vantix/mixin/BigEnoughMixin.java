package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import java.util.concurrent.Executor;
import net.minecraft.ReportedException;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.StitcherException;
import org.spongepowered.asm.mixin.Mixin;
import vantix.look.BigEnough;

/** See {@link BigEnough}. */
@Mixin(SpriteLoader.class)
public abstract class BigEnoughMixin {
    @WrapMethod(method = "stitch")
    private SpriteLoader.Preparations vantix$grow(List<SpriteContents> sprites, int levels, Executor threads, Operation<SpriteLoader.Preparations> stitch) {
        BigEnough big = BigEnough.grow(sprites, levels);
        if (big == null) return stitch.call(sprites, levels, threads);
        SpriteLoader.Preparations made;
        try {
            made = stitch.call(sprites, levels, threads);
        } catch (ReportedException e) {
            if (!(e.getCause() instanceof StitcherException)) throw e;
            big.back();
            return stitch.call(sprites, levels, threads);
        }
        big.done();
        return made;
    }
}
