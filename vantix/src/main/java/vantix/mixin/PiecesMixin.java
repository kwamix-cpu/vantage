package vantix.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import vantix.world.Pieces;

import java.util.List;

@Mixin(StructureTemplate.class)
public abstract class PiecesMixin {
    @ModifyVariable(method = "processBlockInfos", at = @At("HEAD"), argsOnly = true)
    private static List<StructureTemplate.StructureBlockInfo> vantix$near(List<StructureTemplate.StructureBlockInfo> blocks, @Local(argsOnly = true) StructurePlaceSettings how, @Local(argsOnly = true, ordinal = 0) BlockPos at) {
        return Pieces.near(how, at, blocks);
    }
}
