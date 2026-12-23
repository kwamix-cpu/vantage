package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.fabricmc.fabric.api.client.creativetab.v1.FabricCreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;

/** With tabs of mods, the creative inventory can remember a page that isn't there anymore. It opens on the last one then. */
@Mixin(value = CreativeModeInventoryScreen.class, priority = 1100)
public abstract class TabPageMixin {
    @WrapMethod(method = "getPage", remap = false)
    private int vantix$there(CreativeModeTab tab, Operation<Integer> page) {
        return Math.clamp(page.call(tab), 0, Math.max(0, ((FabricCreativeModeInventoryScreen) this).getPageCount() - 1));
    }
}
