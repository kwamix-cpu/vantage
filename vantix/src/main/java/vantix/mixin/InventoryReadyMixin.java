package vantix.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.perf.StartBeside;

/** Opening the inventory for the first time stuttered while Java loaded its code. It's loaded once the game is up. */
@Mixin(Minecraft.class)
public abstract class InventoryReadyMixin {
    @Inject(method = "onGameLoadFinished", at = @At("TAIL"))
    private void vantix$load(CallbackInfo ci) {
        // names of classes that only the inventory uses; they reach the rest
        Class<?>[] first = {net.minecraft.client.gui.screens.inventory.InventoryScreen.class, net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen.class,
                net.minecraft.client.gui.screens.recipebook.CraftingRecipeBookComponent.class, net.minecraft.client.gui.screens.recipebook.RecipeBookPage.class,
                net.minecraft.client.gui.screens.recipebook.RecipeButton.class, net.minecraft.client.gui.screens.recipebook.OverlayRecipeComponent.class,
                net.minecraft.client.gui.screens.recipebook.GhostSlots.class, net.minecraft.client.gui.screens.inventory.EffectsInInventory.class,
                net.minecraft.world.entity.player.StackedItemContents.class, net.minecraft.client.gui.BundleMouseActions.class};
        StartBeside.run("inventory", () -> {
            for (Class<?> c : first) c.getDeclaredMethods();
            return null;
        });
    }
}
