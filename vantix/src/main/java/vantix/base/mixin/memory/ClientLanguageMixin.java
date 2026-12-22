package vantix.base.mixin.memory;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.resources.language.ClientLanguage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.memory.Words;

import java.util.Map;

/** Shares the texts of the chosen language with the game's English ones. */
@Mixin(ClientLanguage.class)
abstract class ClientLanguageMixin {
    @WrapOperation(method = "loadFrom", at = @At(value = "INVOKE", target = "Ljava/util/Map;copyOf(Ljava/util/Map;)Ljava/util/Map;"))
    private static Map<String, String> vantix$share(Map<String, String> texts, Operation<Map<String, String>> copy) {
        Words.share(texts);
        return copy.call(texts);
    }
}
