package vantix.terrain;

import net.minecraft.util.BitStorage;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.Palette;
import net.minecraft.world.level.chunk.PalettedContainer;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;

/** The inside of a {@link PalettedContainer}, to take all blocks out at once instead of one after another. */
public interface Packed<T> {
    BitStorage vantix$storage();

    Palette<T> vantix$palette();

    @SuppressWarnings("unchecked")
    static Packed<BlockState> of(PalettedContainer<BlockState> of) {
        try {
            return (Packed<BlockState>) (Object) Inside.DATA.invokeExact((Object) of);
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    final class Inside {
        private Inside() {}

        /** Found by its type, as that one can't be named here and the field has other names outside development. */
        private static final MethodHandle DATA = find();

        private static MethodHandle find() {
            for (Field f : PalettedContainer.class.getDeclaredFields()) {
                if (!Packed.class.isAssignableFrom(f.getType())) continue;
                try {
                    f.setAccessible(true);
                    return MethodHandles.lookup().unreflectGetter(f).asType(MethodType.methodType(Object.class, Object.class));
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
            throw new IllegalStateException("No blocks in there");
        }
    }
}
