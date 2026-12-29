package vantage.ui;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import vantage.compat.Gfx;
import vantage.compat.Mc;
import vantage.compat.VScreen;

/** One picture on the whole screen: what staff see of a reported one (2.0.1). */
public final class PictureScreen extends VScreen {
    private final ChatFiles.Pic pic;
    private final Screen back;

    private PictureScreen(ChatFiles.Pic pic, Screen back) {
        super(Component.literal("Picture"));
        this.pic = pic;
        this.back = back;
    }

    public static void open(String data, Screen back) {
        ChatFiles.Pic p = new ChatFiles.Pic();
        ChatFiles.load(p, data, () -> {});
        Mc.setScreen(new PictureScreen(p, back));
    }

    @Override protected void drawBackground(Gfx g, int mx, int my, float delta) { g.fill(0, 0, width, height, 0xFF060A12); }

    @Override protected void draw(Gfx g, int mx, int my, float delta) {
        if (pic.id == null) Theme.centered(g, font, pic.error == null ? "Loading..." : pic.error, width / 2, height / 2 - 4, Theme.LABEL);
        else {
            double k = Math.min((width - 20) / (double) pic.w, (height - 40) / (double) pic.h);
            int w = (int) (pic.w * k), h = (int) (pic.h * k);
            g.blit(pic.id, (width - w) / 2, 10, w, h, 0, 0, pic.w, pic.h, pic.w, pic.h, 0xFFFFFFFF);
        }
        Theme.centered(g, font, "Click or press Esc to go back", width / 2, height - 18, Theme.LABEL);
    }

    @Override protected boolean onClick(double x, double y, int button, boolean doubled) { onClose(); return true; }

    @Override public void onClose() {
        if (pic.id != null) Gfx.release(pic.id);
        Mc.setScreen(back);
    }
}
