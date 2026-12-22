package vantix.base.mixin.memory;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.datafixers.DataFixerBuilder;
import net.minecraft.util.datafix.DataFixers;
import org.spongepowered.asm.mixin.Mixin;
import vantix.memory.SaveFixer;

/** Only sets up the converter for older worlds when there is something to convert. */
@Mixin(DataFixers.class)
abstract class SaveFixerMixin {
    @WrapMethod(method = "createFixerUpper")
    private static DataFixerBuilder.Result vantix$later(Operation<DataFixerBuilder.Result> setUp) {
        return SaveFixer.result(() -> setUp.call().fixer());
    }
}
