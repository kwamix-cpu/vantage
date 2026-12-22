package vantix.speed.mixin.brain;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.storage.SectionStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.Optional;

@Mixin(SectionStorage.class)
interface PoiManagerAccess {
    @Accessor("levelHeightAccessor") LevelHeightAccessor vantix$height();

    @Accessor("storage") <R> Long2ObjectMap<Optional<R>> vantix$storage();

    @Invoker("getOrLoad") <R> Optional<R> vantix$load(long part);
}
