package vantix.mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.feature.NameTagFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.text.Words;

@Mixin(targets = "net.minecraft.client.renderer.feature.NameTagFeatureRenderer$GlyphRenderer")
public abstract class NamePenMixin implements Words.Pen {
    @Shadow @Final private Matrix4f pose;
    @Shadow private int lightCoords;
    @Shadow private Font.DisplayMode displayMode;
    @Shadow @Final NameTagFeatureRenderer this$0;

    @Override public VertexConsumer vantix$to(RenderType type) { return ((TextTypeInvoker) this$0).vantix$builder(type); }
    @Override public Matrix4fc vantix$pose() { return pose; }
    @Override public int vantix$light() { return lightCoords; }
    @Override public Font.DisplayMode vantix$mode() { return displayMode; }
}
