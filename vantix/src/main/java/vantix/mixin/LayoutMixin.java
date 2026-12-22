package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.pools.LegacySinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import vantix.world.FreeSpace;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Lays out villages and other structures of many pieces, the same as the game does but with far less work. */
@Mixin(targets = "net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement$Placer")
public abstract class LayoutMixin {
    /** The pieces tried at one spot: how often, and how many places each can be joined at. */
    @Unique private final Map<StructurePoolElement, int[]> vantix$tried = new IdentityHashMap<>();

    @WrapOperation(method = "tryPlacingChildren", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/shapes/Shapes;create(Lnet/minecraft/world/phys/AABB;)Lnet/minecraft/world/phys/shapes/VoxelShape;"))
    private VoxelShape vantix$box(AABB box, Operation<VoxelShape> game) { return new FreeSpace(box); }

    @WrapOperation(method = "tryPlacingChildren", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/shapes/Shapes;joinIsNotEmpty(Lnet/minecraft/world/phys/shapes/VoxelShape;Lnet/minecraft/world/phys/shapes/VoxelShape;Lnet/minecraft/world/phys/shapes/BooleanOp;)Z"))
    private boolean vantix$blocked(VoxelShape free, VoxelShape piece, BooleanOp op, Operation<Boolean> game) {
        return piece instanceof FreeSpace p ? !FreeSpace.fits(free, p) : game.call(free, piece, op);
    }

    @WrapOperation(method = "tryPlacingChildren", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/shapes/Shapes;joinUnoptimized(Lnet/minecraft/world/phys/shapes/VoxelShape;Lnet/minecraft/world/phys/shapes/VoxelShape;Lnet/minecraft/world/phys/shapes/BooleanOp;)Lnet/minecraft/world/phys/shapes/VoxelShape;"))
    private VoxelShape vantix$take(VoxelShape free, VoxelShape piece, BooleanOp op, Operation<VoxelShape> game) {
        return piece instanceof FreeSpace p ? FreeSpace.take(free, p) : game.call(free, piece, op);
    }

    @WrapOperation(method = "tryPlacingChildren", at = @At(value = "INVOKE", target = "Lcom/google/common/collect/Lists;newArrayList()Ljava/util/ArrayList;", remap = false))
    private ArrayList<StructurePoolElement> vantix$spot(Operation<ArrayList<StructurePoolElement>> game) {
        vantix$tried.clear();
        return game.call();
    }

    /**
     * A likelier piece is in the list more than once. When it didn't fit in any of the four directions it won't the next
     * time, so then only the random numbers are used up that the game would have used, and the layout stays the same.
     */
    @WrapOperation(method = "tryPlacingChildren", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/structure/pools/StructurePoolElement;getShuffledJigsawBlocks(Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplateManager;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Rotation;Lnet/minecraft/util/RandomSource;)Ljava/util/List;", ordinal = 1))
    private List<StructureTemplate.JigsawBlockInfo> vantix$again(StructurePoolElement piece, StructureTemplateManager templates, BlockPos at, Rotation turned, RandomSource random, Operation<List<StructureTemplate.JigsawBlockInfo>> game) {
        if (piece.getClass() != SinglePoolElement.class && piece.getClass() != LegacySinglePoolElement.class) return game.call(piece, templates, at, turned, random);
        int[] tried = vantix$tried.get(piece);
        if (tried != null && tried[0] >= 4) {
            for (int left = tried[1]; left > 1; left--) random.nextInt(left);
            return List.of();
        }
        List<StructureTemplate.JigsawBlockInfo> joins = game.call(piece, templates, at, turned, random);
        if (tried == null) vantix$tried.put(piece, tried = new int[2]);
        tried[0]++;
        tried[1] = joins.size();
        return joins;
    }
}
