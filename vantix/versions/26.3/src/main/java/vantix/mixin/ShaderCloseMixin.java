package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.renderpearl.frontend.shaders.SPIRVModule;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;

/** Giving back what a shader needed while it was made takes a moment, and there are hundreds. Nothing waits for it, so it's done beside the game. */
@Mixin(SPIRVModule.class)
public abstract class ShaderCloseMixin {
    @WrapMethod(method = "close")
    private void vantix$beside(Operation<Void> close) { Util.backgroundExecutor().execute(close::call); }
}
