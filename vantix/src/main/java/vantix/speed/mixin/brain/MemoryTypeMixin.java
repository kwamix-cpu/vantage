package vantix.speed.mixin.brain;

import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantix.speed.MemoryId;

import java.util.concurrent.atomic.AtomicInteger;

@Mixin(MemoryModuleType.class)
abstract class MemoryTypeMixin implements MemoryId {
    @Unique private static AtomicInteger vantix$next;
    /** One more than its number, 0 before it has one. */
    @Unique private int vantix$id;

    @Override
    public int vantix$id() {
        int n = vantix$id;
        return n != 0 ? n - 1 : vantix$give();
    }

    @Unique
    private int vantix$give() {
        synchronized (MemoryModuleType.class) {
            if (vantix$next == null) vantix$next = new AtomicInteger();
            if (vantix$id == 0) vantix$id = vantix$next.incrementAndGet();
            return vantix$id - 1;
        }
    }
}
