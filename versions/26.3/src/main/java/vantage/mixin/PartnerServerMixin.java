package vantage.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A "Vantage Partner" tag on partner servers in the server list (partners in client.json). require = 0: never breaks the list. */
@Mixin(ServerSelectionList.OnlineServerEntry.class)
public abstract class PartnerServerMixin {
    @Inject(method = "extractContent", at = @At("TAIL"), require = 0)
    private void vantage$partner(GuiGraphicsExtractor g, int mouseX, int mouseY, boolean hovered, float delta, CallbackInfo ci) {
        try {
            ServerSelectionList.OnlineServerEntry self = (ServerSelectionList.OnlineServerEntry) (Object) this;
            String p = vantage.remote.Remote.partner(self.getServerData().ip);
            if (p == null) return;
            var font = Minecraft.getInstance().font;
            String t = "\u2726 Overglow Partner";
            int x = self.getContentRight() - font.width(t) - 2;
            new vantage.compat.Gfx(g).text(font, t, x, self.getContentBottom() - 10, 0xFFFF55FF, true);
        } catch (Throwable ignored) {
        }
    }
}
