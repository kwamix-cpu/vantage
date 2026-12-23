package vantix.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Asks one of the game's own asset paths if there's a file behind it. */
@Mixin(targets = "net.minecraft.server.packs.linkfs.LinkFSPath")
public interface LinkPathInvoker {
    @Invoker("exists") boolean vantix$exists();
}
