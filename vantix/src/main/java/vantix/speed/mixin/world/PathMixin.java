package vantix.speed.mixin.world;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.BinaryHeap;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.Target;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Puts together where a path may lead to without streams. */
@Mixin(PathFinder.class)
abstract class PathMixin {
    @Shadow @Final private NodeEvaluator nodeEvaluator;
    @Shadow @Final private BinaryHeap openSet;

    @Shadow private Path findPath(Node from, Map<Target, BlockPos> to, float length, int reach, float more) { throw new AssertionError(); }

    @WrapMethod(method = "findPath(Lnet/minecraft/world/level/PathNavigationRegion;Lnet/minecraft/world/entity/Mob;Ljava/util/Set;FIF)Lnet/minecraft/world/level/pathfinder/Path;")
    private Path vantix$find(PathNavigationRegion level, Mob who, Set<BlockPos> to, float length, int reach, float more, Operation<Path> game) {
        openSet.clear();
        nodeEvaluator.prepare(level, who);
        Node from = nodeEvaluator.getStart();
        if (from == null) return null;
        // the kind the game's way makes, as the order in it decides between two equally good ones
        Map<Target, BlockPos> all = new HashMap<>();
        for (BlockPos p : to) {
            if (all.putIfAbsent(nodeEvaluator.getTarget(p.getX(), p.getY(), p.getZ()), p) != null) throw new IllegalStateException("Duplicate target " + p);
        }
        Path path = findPath(from, all, length, reach, more);
        nodeEvaluator.done();
        return path;
    }
}
