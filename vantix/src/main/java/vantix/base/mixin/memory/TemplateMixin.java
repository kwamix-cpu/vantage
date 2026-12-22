package vantix.base.mixin.memory;

import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.memory.Templates;

/** Remembers when a structure was last used, and whether it came from a file and is still the same as there. */
@Mixin(StructureTemplate.class)
abstract class TemplateMixin implements Templates.Template {
    @Unique private volatile long vantix$used;
    @Unique private volatile boolean vantix$fromFile;

    @Inject(method = "load", at = @At("RETURN"))
    private void vantix$loaded(CallbackInfo ci) {
        vantix$fromFile = true;
    }

    @Inject(method = {"fillFromWorld", "setAuthor"}, at = @At("HEAD"))
    private void vantix$changed(CallbackInfo ci) {
        vantix$fromFile = false;
    }

    @Override
    public void vantix$use(long time) {
        vantix$used = time;
    }

    @Override
    public boolean vantix$idleSince(long time) {
        return vantix$fromFile && vantix$used - time < 0;
    }
}
