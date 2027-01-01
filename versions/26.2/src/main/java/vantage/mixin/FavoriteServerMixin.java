package vantage.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantage.compat.Gfx;
import vantage.ui.Favorites;

/** The star behind each server's name in the server list: click it to show that server on the main menu. */
@Mixin(ServerSelectionList.OnlineServerEntry.class)
public abstract class FavoriteServerMixin {
    @Shadow @Final private JoinMultiplayerScreen screen;

    @Inject(method = "extractContent", at = @At("TAIL"), require = 0)
    private void vantage$star(GuiGraphicsExtractor g, int mx, int my, boolean hovered, float delta, CallbackInfo ci) {
        ServerSelectionList.OnlineServerEntry self = (ServerSelectionList.OnlineServerEntry) (Object) this;
        Favorites.star(new Gfx(g), self.getServerData(), screen.getServers(), self.getContentX(), self.getContentY(), mx, my);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$pick(MouseButtonEvent e, boolean doubled, CallbackInfoReturnable<Boolean> ci) {
        ServerSelectionList.OnlineServerEntry self = (ServerSelectionList.OnlineServerEntry) (Object) this;
        if (Favorites.click(self.getServerData(), screen.getServers(), self.getContentX(), self.getContentY(), e.x(), e.y())) ci.setReturnValue(true);
    }
}
