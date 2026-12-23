package vantix.mixin;

import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.text.Templates;

import java.util.function.Consumer;

/** See {@link Templates}. */
@Mixin(TranslatableContents.class)
public abstract class TemplateMixin {
    @Shadow @Final private static FormattedText TEXT_PERCENT;
    @Shadow @Final private Object[] args;

    @Shadow public abstract FormattedText getArgument(int index);

    @Inject(method = "decomposeTemplate", at = @At("HEAD"), cancellable = true)
    private void vantix$parts(String line, Consumer<FormattedText> out, CallbackInfo ci) {
        Templates.Template template = Templates.of(line, args.length, TEXT_PERCENT);
        if (template == null) return;
        for (Object part : template.parts()) out.accept(part instanceof Integer value ? getArgument(value) : (FormattedText) part);
        ci.cancel();
    }
}
