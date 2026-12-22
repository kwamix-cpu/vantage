package vantix.base.mixin.memory;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.locale.Language;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.memory.Words;

import java.util.Map;

/** Remembers the game's English texts, see {@link Words}. */
@Mixin(Language.class)
abstract class EnglishMixin {
    @ModifyExpressionValue(method = "loadDefault", at = @At(value = "INVOKE", target = "Ljava/util/Map;copyOf(Ljava/util/Map;)Ljava/util/Map;"))
    private static Map<String, String> vantix$english(Map<String, String> texts) {
        return Words.english(texts);
    }
}
