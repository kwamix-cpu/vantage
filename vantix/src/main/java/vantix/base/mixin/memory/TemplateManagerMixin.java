package vantix.base.mixin.memory;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.memory.Templates;

import java.util.Map;
import java.util.Optional;

/** Drops the structures that haven't been used for a while, see {@link Templates}. */
@Mixin(StructureTemplateManager.class)
abstract class TemplateManagerMixin implements Templates {
    @Shadow @Final private Map<Identifier, Optional<StructureTemplate>> structureRepository;

    @Inject(method = "get", at = @At("RETURN"))
    private void vantix$used(Identifier id, CallbackInfoReturnable<Optional<StructureTemplate>> cir) {
        cir.getReturnValue().ifPresent(template -> ((Template) template).vantix$use(System.nanoTime()));
    }

    /** Called from the server's own thread, the one that saves structures too. */
    @Override
    public void vantix$dropIdle() {
        long since = System.nanoTime() - IDLE;
        structureRepository.values().removeIf(template -> template.isPresent() && ((Template) template.get()).vantix$idleSince(since));
    }
}
