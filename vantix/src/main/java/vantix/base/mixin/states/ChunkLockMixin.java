package vantix.base.mixin.states;

import net.minecraft.util.ThreadingDetector;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import vantix.memory.ChunkUser;

import java.util.concurrent.atomic.AtomicReferenceFieldUpdater;

/** The check that no two threads change a piece of chunk at once takes one field here, not five objects. */
// after the mods that take the check out, which can only be added to by a later one
@Mixin(value = PalettedContainer.class, priority = 1200)
public abstract class ChunkLockMixin implements ChunkUser {
    @Unique private static final AtomicReferenceFieldUpdater<PalettedContainer, Thread> vantix$USER = AtomicReferenceFieldUpdater.newUpdater(PalettedContainer.class, Thread.class, "vantix$user");
    @Unique private static final ThreadingDetector vantix$UNUSED = new ThreadingDetector("PalettedContainer");
    @Unique private volatile @Nullable Thread vantix$user;

    @Redirect(method = "<init>*", at = @At(value = "NEW", target = "(Ljava/lang/String;)Lnet/minecraft/util/ThreadingDetector;"))
    private static ThreadingDetector vantix$one(String name) { return vantix$UNUSED; }

    // another mod may have taken the check out
    @Redirect(method = "acquire", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ThreadingDetector;checkAndLock()V"), require = 0)
    private void vantix$enter(ThreadingDetector unused) { ChunkUser.enter(this); }

    @Redirect(method = "release", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ThreadingDetector;checkAndUnlock()V"), require = 0)
    private void vantix$leave(ThreadingDetector unused) { ChunkUser.leave(this); }

    @Override public @Nullable Thread vantix$user() { return vantix$user; }

    @Override public boolean vantix$user(@Nullable Thread was, @Nullable Thread now) { return vantix$USER.compareAndSet((PalettedContainer<?>) (Object) this, was, now); }
}
