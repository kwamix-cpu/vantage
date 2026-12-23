package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.SheetedDecalTextureGenerator;
import net.minecraft.core.Direction;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Cracks on a block being broken worked out how each side is turned for every corner. There are only six answers. */
@Mixin(SheetedDecalTextureGenerator.class)
public abstract class DecalTurnMixin {
    @Unique private static final Quaternionf[] vantix$turns = java.util.Arrays.stream(Direction.values()).map(Direction::getRotation).toArray(Quaternionf[]::new);

    @WrapOperation(method = "setNormal", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/Direction;getRotation()Lorg/joml/Quaternionf;"))
    private Quaternionf vantix$turned(Direction side, Operation<Quaternionf> make) { return vantix$turns[side.ordinal()]; }

    // 26.3 asks in one more place
    @WrapOperation(method = "setSheetedDecalUv", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/Direction;getRotation()Lorg/joml/Quaternionf;"), require = 0)
    private static Quaternionf vantix$turnedToo(Direction side, Operation<Quaternionf> make) { return vantix$turns[side.ordinal()]; }
}
