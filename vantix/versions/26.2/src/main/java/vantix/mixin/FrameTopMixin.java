package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.serialization.Codec;
import java.io.File;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.perf.FrameTop;

/** See {@link FrameTop}. */
@Mixin(Options.class)
public abstract class FrameTopMixin {
    @Shadow private File optionsFile;

    @ModifyExpressionValue(method = "<init>", at = @At(value = "CONSTANT", args = "intValue=26"), slice = @Slice(
        from = @At(value = "CONSTANT", args = "stringValue=options.framerateLimit"), to = @At(value = "CONSTANT", args = "intValue=260")))
    private int vantix$steps(int game) { return FrameTop.NONE / 10; }

    @ModifyExpressionValue(method = "<init>", at = @At(value = "CONSTANT", args = "intValue=260"))
    private int vantix$most(int game) { return FrameTop.NONE; }

    @ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/mojang/serialization/Codec;intRange(II)Lcom/mojang/serialization/Codec;", ordinal = 0),
        slice = @Slice(from = @At(value = "CONSTANT", args = "stringValue=options.framerateLimit")))
    private Codec<Integer> vantix$stored(Codec<Integer> game) { return game.xmap(v -> v, FrameTop::stored); }

    @ModifyExpressionValue(method = {"lambda$new$4", "lambda$new$5"}, at = @At(value = "CONSTANT", args = "intValue=260"))
    private static int vantix$name(int game) { return FrameTop.NONE; }

    @Inject(method = "save", at = @At("RETURN"))
    private void vantix$save(CallbackInfo ci) { FrameTop.save((Options) (Object) this); }

    @Inject(method = "load", at = @At("RETURN"))
    private void vantix$load(CallbackInfo ci) { FrameTop.load((Options) (Object) this, !optionsFile.exists()); }
}
