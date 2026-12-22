package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.compat.Placed;

import java.util.ArrayList;

@Mixin(targets = "net.minecraft.client.renderer.state.gui.GuiRenderState$Node")
public abstract class MenuLayerMixin {
    @WrapOperation(method = {"addItem", "addText", "addPicturesInPictureState", "addGuiElement"}, at = @At(value = "NEW", target = "()Ljava/util/ArrayList;"))
    private ArrayList<?> vantix$list(Operation<ArrayList<?>> game) { return new Placed<>(); }
}
