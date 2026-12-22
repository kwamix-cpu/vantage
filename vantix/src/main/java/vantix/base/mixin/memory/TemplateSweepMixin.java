package vantix.base.mixin.memory;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.memory.Templates;

/** Looks every half a minute whether there are structures to drop. */
@Mixin(MinecraftServer.class)
abstract class TemplateSweepMixin {
    @Shadow @Final private StructureTemplateManager structureTemplateManager;
    @Shadow private int tickCount;

    @Inject(method = "tickServer", at = @At("RETURN"))
    private void vantix$sweep(CallbackInfo ci) {
        if (tickCount % 600 == 0) ((Templates) structureTemplateManager).vantix$dropIdle();
    }
}
