package vantix.memory;

import com.mojang.datafixers.DataFixerBuilder;
import com.mojang.serialization.Dynamic;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.util.filefix.FileFixException;
import net.minecraft.util.filefix.FileFixerUpper;
import net.minecraft.util.worldupdate.UpgradeProgress;
import net.minecraft.world.level.storage.LevelStorageSource;

import java.nio.file.Path;
import java.io.IOException;
import java.util.List;
import java.util.function.Supplier;

/** Converts the folders of older worlds. Like {@link SaveFixer}, it's only set up for a world that is older. */
public final class FolderFixer extends FileFixerUpper {
    private final Supplier<FileFixerUpper> setUp;

    public FolderFixer(DataFixerBuilder.Result saves, Supplier<FileFixerUpper> setUp) {
        super(saves, List.of(), 0);
        this.setUp = setUp;
    }

    private static int now() {
        return SharedConstants.getCurrentVersion().dataVersion().version();
    }

    @Override
    public boolean requiresFileFixing(int version) {
        return version < now() && setUp.get().requiresFileFixing(version);
    }

    @Override
    public Dynamic<?> fix(LevelStorageSource.LevelStorageAccess world, Dynamic<?> level, UpgradeProgress progress, int toVersion) throws FileFixException {
        return NbtUtils.getDataVersion(level) < now() ? setUp.get().fix(world, level, progress, toVersion) : super.fix(world, level, progress, toVersion);
    }

    @Override
    public void applyFileFixers(UpgradeProgress progress, int version, int toVersion, Path folder) throws IOException {
        setUp.get().applyFileFixers(progress, version, toVersion, folder);
    }
}
