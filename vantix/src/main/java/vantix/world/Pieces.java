package vantix.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import vantix.compat.Hooks;

import java.util.ArrayList;
import java.util.List;

/**
 * A piece of a structure is put down chunk by chunk. For each chunk the game works out every block of the whole piece and
 * then leaves out those of other chunks; here those are left out first.
 */
public final class Pieces {
    private Pieces() {}

    public static List<StructureTemplate.StructureBlockInfo> near(StructurePlaceSettings how, BlockPos at, List<StructureTemplate.StructureBlockInfo> blocks) {
        BoundingBox box = how.getBoundingBox();
        if (box == null || blocks.size() < 64) return blocks;
        for (StructureProcessor p : how.getProcessors()) if (!Hooks.oneByOne(p, how)) return blocks;
        Mirror mirror = how.getMirror();
        Rotation turned = how.getRotation();
        int px = how.getRotationPivot().getX(), pz = how.getRotationPivot().getZ();
        // x and z here are ax * x + bx * z + cx and az * x + bz * z + cz there
        int mx = mirror == Mirror.FRONT_BACK ? -1 : 1, mz = mirror == Mirror.LEFT_RIGHT ? -1 : 1;
        int ax = 0, bx = 0, cx = at.getX(), az = 0, bz = 0, cz = at.getZ();
        switch (turned) {
            case COUNTERCLOCKWISE_90 -> { bx = mz; cx += px - pz; az = -mx; cz += px + pz; }
            case CLOCKWISE_90 -> { bx = -mz; cx += px + pz; az = mx; cz += pz - px; }
            case CLOCKWISE_180 -> { ax = -mx; cx += px + px; bz = -mz; cz += pz + pz; }
            default -> { ax = mx; bz = mz; }
        }
        int x0 = box.minX(), x1 = box.maxX(), z0 = box.minZ(), z1 = box.maxZ();
        List<StructureTemplate.StructureBlockInfo> near = new ArrayList<>();
        for (StructureTemplate.StructureBlockInfo b : blocks) {
            BlockPos p = b.pos();
            int bxx = p.getX(), bzz = p.getZ();
            int x = ax * bxx + bx * bzz + cx, z = az * bxx + bz * bzz + cz;
            if (x >= x0 && x <= x1 && z >= z0 && z <= z1) near.add(b);
        }
        return near;
    }
}
