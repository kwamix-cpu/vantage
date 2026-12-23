package vantix.draw;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2fc;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/** The shine of an enchanted item in a menu, laid over the item's picture. All of them are drawn in one go. */
public final class Shine implements GuiElementRenderState {
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath("vantix", "pipeline/shine"))
            .withVertexShader(Identifier.fromNamespaceAndPath("vantix", "core/shine"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("vantix", "core/shine"))
            .withBindGroupLayout(BindGroupLayouts.SAMPLER1)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_LIGHTMAP_COLOR)
            .withColorTargetState(new ColorTargetState(BlendFunction.GLINT))
            .build();
    private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/misc/enchanted_glint_item.png");

    private static Matrix4f move = new Matrix4f();
    private static @Nullable TextureSetup textures;

    /** At the start of a frame's items: all of a frame's shines move as one. */
    public static void frame() {
        move = TextureTransform.GLINT_TEXTURING.createMatrix();
        textures = null;
    }

    private static TextureSetup textures(GpuTextureView pictures) {
        if (textures == null || textures.texure0() != pictures) {
            textures = TextureSetup.doubleTexture(pictures, RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST),
                    Minecraft.getInstance().getTextureManager().getTexture(TEXTURE).getTextureView(), RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR));
        }
        return textures;
    }

    private final GuiItemRenderState item;
    private final TextureSetup setup;
    private final float[] uv;
    private final int left, top, size;

    /** {@code left} and {@code top} say where the item's picture is in the texture with all pictures, whose first row is the lowest. */
    public Shine(GuiItemRenderState item, GpuTextureView pictures, float[] uv, int left, int top, int size) {
        this.item = item;
        this.setup = textures(pictures);
        this.uv = uv;
        this.left = left;
        this.top = top;
        this.size = size;
    }

    @Override public void buildVertices(VertexConsumer to) {
        int x = item.x(), y = item.y();
        corner(to, x, y, uv[0], uv[1], left, top);
        corner(to, x, y + 16, uv[0], uv[3], left, top - size);
        corner(to, x + 16, y + 16, uv[2], uv[3], left + size, top - size);
        corner(to, x + 16, y, uv[2], uv[1], left + size, top);
    }

    private void corner(VertexConsumer to, float x, float y, float u, float v, int px, int py) {
        Matrix3x2fc at = item.pose();
        to.addVertex(at.m00() * x + at.m10() * y + at.m20(), at.m01() * x + at.m11() * y + at.m21(), 0)
                .setUv(move.m00() * u + move.m10() * v + move.m30(), move.m01() * u + move.m11() * v + move.m31()).setUv2(px, py).setColor(-1);
    }

    @Override public RenderPipeline pipeline() { return PIPELINE; }
    @Override public TextureSetup textureSetup() { return setup; }
    @Override public @Nullable ScreenRectangle scissorArea() { return item.scissorArea(); }
    @Override public @Nullable ScreenRectangle bounds() { return item.bounds(); }
}
