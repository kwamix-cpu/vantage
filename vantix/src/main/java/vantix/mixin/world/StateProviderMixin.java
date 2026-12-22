package vantix.mixin.world;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.feature.stateproviders.RandomizedIntStateProvider;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** It remembers the property of the block it was asked for last; with several chunks at once that may be another chunk's block. */
@Mixin(RandomizedIntStateProvider.class)
public abstract class StateProviderMixin {
    @Shadow @Final private String propertyName;

    @ModifyExpressionValue(method = "getState", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, ordinal = 2, target = "Lnet/minecraft/world/level/levelgen/feature/stateproviders/RandomizedIntStateProvider;property:Lnet/minecraft/world/level/block/state/properties/IntegerProperty;"))
    private IntegerProperty vantix$own(IntegerProperty last, @Local BlockState state) {
        if (state.hasProperty(last)) return last;
        for (Property<?> p : state.getProperties()) if (p instanceof IntegerProperty i && p.getName().equals(propertyName)) return i;
        return last;
    }
}
