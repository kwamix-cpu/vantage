package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.packs.FixedPathPackResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

/** Looking for a file that isn't in the game's own assets folder threw and caught an error for each one, thousands of times while loading. */
@Mixin(FixedPathPackResources.class)
public abstract class PackLookMixin {
    @WrapOperation(method = "lambda$getResource$0", at = @At(value = "INVOKE", target = "Ljava/nio/file/Files;exists(Ljava/nio/file/Path;[Ljava/nio/file/LinkOption;)Z"))
    private boolean vantix$there(Path path, LinkOption[] how, Operation<Boolean> look) {
        return path instanceof LinkPathInvoker p ? p.vantix$exists() : look.call(path, how);
    }
}
