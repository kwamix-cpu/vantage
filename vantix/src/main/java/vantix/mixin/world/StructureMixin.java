package vantix.mixin.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.structures.NetherFortressStructure;
import net.minecraft.world.level.levelgen.structure.structures.StrongholdStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Strongholds and fortresses count their rooms in one place for the whole game, so only one is laid out at a time. */
@Mixin(Structure.class)
public abstract class StructureMixin {
    @WrapOperation(method = "generate", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/structure/Structure$GenerationStub;getPiecesBuilder()Lnet/minecraft/world/level/levelgen/structure/pieces/StructurePiecesBuilder;"))
    private StructurePiecesBuilder vantix$one(Structure.GenerationStub stub, Operation<StructurePiecesBuilder> pieces) {
        if (!((Object) this instanceof StrongholdStructure) && !((Object) this instanceof NetherFortressStructure)) return pieces.call(stub);
        synchronized (StrongholdStructure.class) { return pieces.call(stub); }
    }
}
