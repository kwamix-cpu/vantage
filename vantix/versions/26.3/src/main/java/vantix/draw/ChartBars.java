package vantix.draw;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.ColoredRectangleRenderState;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;

/** The charts of the debug screen are hundreds of bars, and the game sorts each one into the screen by itself. Here they go in together. */
public final class ChartBars {
    private static final List<ColoredRectangleRenderState> BARS = new ArrayList<>();
    private static boolean on;

    private ChartBars() {}

    public static void begin() { on = true; }

    public static void end(GuiRenderState screen) {
        send(screen);
        on = false;
    }

    /** Whether this one waits for the others. */
    public static boolean takes(GuiRenderState screen, GuiElementRenderState one) {
        if (!on) return false;
        if (one instanceof ColoredRectangleRenderState bar && bar.bounds() != null) {
            if (!BARS.isEmpty()) {
                ColoredRectangleRenderState first = BARS.getFirst();
                if (first.pipeline() != bar.pipeline() || !java.util.Objects.equals(first.scissorArea(), bar.scissorArea()) || !first.textureSetup().equals(bar.textureSetup())) send(screen);
            }
            BARS.add(bar);
            return true;
        }
        send(screen);
        return false;
    }

    public static void send(GuiRenderState screen) {
        if (BARS.isEmpty()) return;
        GuiElementRenderState all = BARS.size() == 1 ? BARS.getFirst() : new Together(BARS.toArray(ColoredRectangleRenderState[]::new));
        BARS.clear();
        boolean was = on;
        on = false;
        screen.addGuiElement(all);
        on = was;
    }

    private record Together(ColoredRectangleRenderState[] bars, ScreenRectangle bounds) implements GuiElementRenderState {
        Together(ColoredRectangleRenderState[] bars) { this(bars, around(bars)); }

        private static ScreenRectangle around(ColoredRectangleRenderState[] bars) {
            int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE;
            for (var bar : bars) {
                ScreenRectangle b = bar.bounds();
                x0 = Math.min(x0, b.left());
                y0 = Math.min(y0, b.top());
                x1 = Math.max(x1, b.right());
                y1 = Math.max(y1, b.bottom());
            }
            return new ScreenRectangle(x0, y0, x1 - x0, y1 - y0);
        }

        @Override public void buildVertices(VertexConsumer to) { for (var bar : bars) bar.buildVertices(to); }
        @Override public RenderPipeline pipeline() { return bars[0].pipeline(); }
        @Override public TextureSetup textureSetup() { return bars[0].textureSetup(); }
        @Override public ScreenRectangle scissorArea() { return bars[0].scissorArea(); }
    }
}
