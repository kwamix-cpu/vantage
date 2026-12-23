package vantix.mixin.with.polytone;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerMenu.class)
public interface MenuTypeAccessor {
    @Accessor("menuType") @Nullable MenuType<?> vantix$type();
}
