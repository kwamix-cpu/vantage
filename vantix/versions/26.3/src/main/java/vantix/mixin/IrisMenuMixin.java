package vantix.mixin;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.start.Ask;

/** Offers Vulkan in the shader menu, while the game uses OpenGL. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.gui.screen.ShaderPackScreen")
public abstract class IrisMenuMixin extends Screen {
    @Shadow(remap = false) private boolean guiHidden;

    protected IrisMenuMixin(Component title) { super(title); }

    @Shadow(remap = false) public abstract void applyChanges();

    @Inject(method = "init", at = @At("TAIL"), require = 0)
    private void vantix$offer(CallbackInfo ci) {
        if (guiHidden || !Ask.offers()) return;
        addRenderableWidget(Button.builder(Component.literal("Try Vulkan"), b -> {
            // another screen would forget the pack picked in this one
            applyChanges();
            Ask.shaders(minecraft, this);
        }).bounds(4, 6, 80, 20).build());
    }
}
