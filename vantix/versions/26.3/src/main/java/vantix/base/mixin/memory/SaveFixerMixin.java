package vantix.base.mixin.memory;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.datafixers.DataFixerBuilder;
import net.minecraft.SharedConstants;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.filefix.FileFixerUpper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import vantix.memory.FolderFixer;
import vantix.memory.SaveFixer;

/** Only sets up the converters for older worlds when there is something to convert. */
@Mixin(DataFixers.class)
abstract class SaveFixerMixin {
    @Shadow
    private static void addFixers(DataFixerBuilder saves, FileFixerUpper.Builder folders) {
        throw new AssertionError();
    }

    @Unique
    private static FileFixerUpper vantix$folders() {
        int version = SharedConstants.getCurrentVersion().dataVersion().version();
        DataFixerBuilder saves = new DataFixerBuilder(version);
        FileFixerUpper.Builder folders = new FileFixerUpper.Builder(version);
        addFixers(saves, folders);
        return folders.build(saves.build());
    }

    @WrapOperation(method = "<clinit>", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/datafix/DataFixers;addFixers(Lcom/mojang/datafixers/DataFixerBuilder;Lnet/minecraft/util/filefix/FileFixerUpper$Builder;)V"))
    private static void vantix$later(DataFixerBuilder saves, FileFixerUpper.Builder folders, Operation<Void> add) {}

    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE", target = "Lcom/mojang/datafixers/DataFixerBuilder;build()Lcom/mojang/datafixers/DataFixerBuilder$Result;"))
    private static DataFixerBuilder.Result vantix$saves(DataFixerBuilder.Result nothing) {
        return SaveFixer.result(() -> {
            int version = SharedConstants.getCurrentVersion().dataVersion().version();
            DataFixerBuilder saves = new DataFixerBuilder(version);
            addFixers(saves, new FileFixerUpper.Builder(version));
            return saves.build().fixer();
        });
    }

    @WrapOperation(method = "<clinit>", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/filefix/FileFixerUpper$Builder;build(Lcom/mojang/datafixers/DataFixerBuilder$Result;)Lnet/minecraft/util/filefix/FileFixerUpper;"))
    private static FileFixerUpper vantix$folderFixer(FileFixerUpper.Builder folders, DataFixerBuilder.Result saves, Operation<FileFixerUpper> build) {
        return new FolderFixer(saves, SaveFixerMixin::vantix$folders);
    }
}
