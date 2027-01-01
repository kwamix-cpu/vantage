package vantage.mixin;

import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A favorite server whose address you edit stays a favorite. */
@Mixin(JoinMultiplayerScreen.class)
public abstract class FavoriteEditMixin {
    @Shadow protected ServerSelectionList serverSelectionList;
    @Shadow private ServerData editingServer;

    @Inject(method = "editServerCallback", at = @At("HEAD"), require = 0)
    private void vantage$favorite(boolean ok, CallbackInfo ci) {
        if (ok && editingServer != null && serverSelectionList.getSelected() instanceof ServerSelectionList.OnlineServerEntry e)
            vantage.ui.Favorites.moved(e.getServerData().ip, editingServer.ip);
    }
}
