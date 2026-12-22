package vantix.mixin;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.pack.ZipNames;

import java.util.zip.ZipFile;

@Mixin(targets = "net.minecraft.server.packs.FilePackResources$SharedZipFileAccess")
public abstract class ZipAccessMixin implements ZipNames.Holder {
    @Shadow private @Nullable ZipFile getOrCreateZipFile() { return null; }
    @Unique private volatile @Nullable ZipNames vantix$names;

    @Override
    public @Nullable ZipNames vantix$names() {
        ZipNames names = vantix$names;
        if (names != null) return names;
        synchronized (this) {
            if (vantix$names == null) {
                ZipFile zip = getOrCreateZipFile();
                if (zip != null) vantix$names = new ZipNames(zip);
            }
            return vantix$names;
        }
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void vantix$forget(CallbackInfo ci) { vantix$names = null; }
}
