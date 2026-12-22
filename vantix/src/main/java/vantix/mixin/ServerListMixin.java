package vantix.mixin;

import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Asks more servers at once, so a few that don't answer don't hold up the rest of the list. */
@Mixin(ServerSelectionList.class)
public abstract class ServerListMixin {
    @ModifyConstant(method = "<clinit>", constant = @Constant(intValue = 5, ordinal = 0))
    private static int vantix$more(int threads) { return Math.max(threads, 24); }
}
