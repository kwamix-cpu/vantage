package vantix.text;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/** Draws letters like the game's own, and tells {@link Words} where they go. */
public record Brush(MultiBufferSource to, Matrix4f pose, Font.DisplayMode mode, int light) implements Font.GlyphVisitor, Words.Pen {
    @Override public void acceptGlyph(TextRenderable.Styled glyph) { draw(glyph); }
    @Override public void acceptEffect(TextRenderable effect) { draw(effect); }

    private void draw(TextRenderable what) { what.render(pose, to.getBuffer(what.renderType(mode)), light, false); }

    @Override public VertexConsumer vantix$to(RenderType type) { return to.getBuffer(type); }
    @Override public Matrix4fc vantix$pose() { return pose; }
    @Override public int vantix$light() { return light; }
    @Override public Font.DisplayMode vantix$mode() { return mode; }
}
