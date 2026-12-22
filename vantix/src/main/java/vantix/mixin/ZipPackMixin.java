package vantix.mixin;

import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.pack.ZipNames;

import java.io.InputStream;
import java.util.Set;

/** Zipped packs are read by way of {@link ZipNames}. */
@Mixin(FilePackResources.class)
public abstract class ZipPackMixin {
    @Shadow private String addPrefix(String path) { return path; }
    @Unique private ZipNames.Holder vantix$zip;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void vantix$zip(PackLocationInfo location, @Coerce Object zip, String prefix, CallbackInfo ci) { vantix$zip = (ZipNames.Holder) zip; }

    @Inject(method = "getResource(Lnet/minecraft/server/packs/PackType;Lnet/minecraft/resources/Identifier;)Lnet/minecraft/server/packs/resources/IoSupplier;", at = @At("HEAD"), cancellable = true)
    private void vantix$get(PackType type, Identifier id, CallbackInfoReturnable<IoSupplier<InputStream>> ci) {
        ZipNames names = vantix$zip.vantix$names();
        if (names != null) ci.setReturnValue(names.get(addPrefix(type.getDirectory() + "/" + id.getNamespace() + "/" + id.getPath())));
    }

    @Inject(method = "getNamespaces", at = @At("HEAD"), cancellable = true)
    private void vantix$namespaces(PackType type, CallbackInfoReturnable<Set<String>> ci) {
        ZipNames names = vantix$zip.vantix$names();
        if (names != null) ci.setReturnValue(names.namespaces(addPrefix(type.getDirectory() + "/")));
    }

    @Inject(method = "listResources", at = @At("HEAD"), cancellable = true)
    private void vantix$list(PackType type, String namespace, String folder, PackResources.ResourceOutput output, CallbackInfo ci) {
        ZipNames names = vantix$zip.vantix$names();
        if (names == null) return;
        names.list(addPrefix(type.getDirectory() + "/" + namespace + "/"), namespace, folder, output);
        ci.cancel();
    }
}
