package vantage.compat;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * The few drawing calls Vantage makes, on any Minecraft version. Everything in Vantage draws through
 * this, so a new Minecraft version only needs changes here.
 */
public final class Gfx {
    public final GuiGraphics raw;

    public Gfx(GuiGraphics raw) { this.raw = raw; }

    public void text(Font f, String s, int x, int y, int color, boolean shadow) {
        if (s == null) return;
        if (vantage.ui.Face.smooth()) {
            raw.drawString(f, visual(s, vantage.ui.Face.style(pixelScale())), x, y, color, shadow);
            return;
        }
        if (!vantage.config.Prefs.Performance.TEXT_CACHE.on()) { raw.drawString(f, s, x, y, color, shadow); return; }
        net.minecraft.util.FormattedCharSequence seq = visual(s, net.minecraft.network.chat.Style.EMPTY);
        raw.drawString(f, seq, x, y, color, shadow);
    }

    /**
     * Strings in display order, kept between frames (1.3.6-beta.19). The game turns every String into display
     * order (ICU bidi and Arabic shaping) each time it's drawn, and the HUD draws the same few dozen strings every
     * frame. Cleared each second, so a nick or language change shows within a second. Render thread only.
     */
    private record Line(String s, net.minecraft.network.chat.Style style) {}

    private static final java.util.HashMap<Line, net.minecraft.util.FormattedCharSequence> VISUAL = new java.util.HashMap<>();
    private static long visualAt;
    private static Object visualLang;

    private static net.minecraft.util.FormattedCharSequence visual(String s, net.minecraft.network.chat.Style style) {
        Line line = new Line(s, style);
        long now = System.currentTimeMillis();
        net.minecraft.locale.Language lang = net.minecraft.locale.Language.getInstance();
        if (now - visualAt > 1000 || lang != visualLang || VISUAL.size() > 1024) {
            VISUAL.clear();
            visualAt = now;
            visualLang = lang;
        }
        net.minecraft.util.FormattedCharSequence seq = VISUAL.get(line);
        if (seq == null) {
            seq = lang.getVisualOrder(vantage.ui.Face.text(s, style));
            VISUAL.put(line, seq);
        }
        return seq;
    }

    public void text(Font f, net.minecraft.network.chat.Component s, int x, int y, int color, boolean shadow) { raw.drawString(f, s, x, y, color, shadow); }

    public void outline(int x, int y, int w, int h, int color) { raw.renderOutline(x, y, w, h, color); }

    public void fill(int x1, int y1, int x2, int y2, int color) { raw.fill(x1, y1, x2, y2, color); }

    public void fillGradient(int x1, int y1, int x2, int y2, int top, int bottom) { raw.fillGradient(x1, y1, x2, y2, top, bottom); }

    public void enableScissor(int x1, int y1, int x2, int y2) { raw.enableScissor(x1, y1, x2, y2); }

    public void disableScissor() { raw.disableScissor(); }

    public void push() { raw.pose().pushMatrix(); }

    public void translate(float x, float y) { raw.pose().translate(x, y); }

    /** Where (x, y) in the current drawing space lands on the screen, in GUI units, into out[0] and out[1]. */
    public void toGui(float x, float y, float[] out) {
        org.joml.Matrix3x2f m = raw.pose();
        out[0] = m.m00() * x + m.m10() * y + m.m20();
        out[1] = m.m01() * x + m.m11() * y + m.m21();
    }

    public void scale(float x, float y) { raw.pose().scale(x, y); }

    /**
     * Screen pixels per drawing unit right now: the game's GUI scale times any scaling Vantage has pushed.
     * Theme uses it to draw rounded shapes at the screen's real resolution instead of in blocky GUI pixels.
     */
    public float pixelScale() {
        org.joml.Matrix3x2f m = raw.pose();
        double s = Math.sqrt(m.m00() * m.m00() + m.m01() * m.m01());
        return (float) (s * net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale());
    }

    /** Draws the region (u, v, uw, vh) of a texture tw x th into (x, y, w, h), tinted by color. */
    public void blit(net.minecraft.resources.Identifier tex, int x, int y, int w, int h, float u, float v, int uw, int vh, int tw, int th, int color) {
        raw.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, tex, x, y, u, v, w, h, uw, vh, tw, th, color);
    }

    /** One of the game's own interface pictures, like "widget/button", stretched as the game stretches it. */
    public void sprite(String name, int x, int y, int w, int h) {
        raw.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, net.minecraft.resources.Identifier.withDefaultNamespace(name), x, y, w, h);
    }

    /** Uploads an ARGB image (row by row) as the texture vantage:name and returns its id. Render thread only. */
    public static net.minecraft.resources.Identifier texture(String name, int w, int h, int[] argb) {
        com.mojang.blaze3d.platform.NativeImage img = new com.mojang.blaze3d.platform.NativeImage(w, h, false);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) img.setPixel(x, y, argb[y * w + x]);
        net.minecraft.resources.Identifier id = Mc.id(name);
        net.minecraft.client.Minecraft.getInstance().getTextureManager()
                .register(id, new net.minecraft.client.renderer.texture.DynamicTexture(() -> "Vantage " + name, img));
        return id;
    }

    /** An ARGB image in 4 sizes, each half the one before, for {@link #smooth}. Any thread. */
    public static com.mojang.blaze3d.platform.NativeImage[] sizes(int w, int h, int[] argb) {
        var out = new com.mojang.blaze3d.platform.NativeImage[4];
        for (int i = 0; i < out.length; i++) {
            if (i > 0) { argb = vantage.ui.Shrink.half(argb, w, h); w /= 2; h /= 2; }
            out[i] = new com.mojang.blaze3d.platform.NativeImage(w, h, false);
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) out[i].setPixel(x, y, argb[y * w + x]);
        }
        return out;
    }

    /** Uploads those as the texture vantage:name, which stays smooth from close by and far away. Render thread only. */
    public static net.minecraft.resources.Identifier smooth(String name, com.mojang.blaze3d.platform.NativeImage[] sizes) {
        net.minecraft.resources.Identifier id = Mc.id(name);
        Smooth now = SMOOTH.get(id);
        if (now != null && now.fits(sizes)) now.write(sizes);   // the same texture again: this frame may be drawing with it already, so it can't go
        else {
            SMOOTH.put(id, now = new Smooth(name, sizes));
            net.minecraft.client.Minecraft.getInstance().getTextureManager().register(id, now);
        }
        return id;
    }

    private static final java.util.Map<net.minecraft.resources.Identifier, Smooth> SMOOTH = new java.util.HashMap<>();

    public static void release(net.minecraft.resources.Identifier id) { SMOOTH.remove(id); net.minecraft.client.Minecraft.getInstance().getTextureManager().release(id); }

    private static final class Smooth extends net.minecraft.client.renderer.texture.AbstractTexture {
        Smooth(String name, com.mojang.blaze3d.platform.NativeImage[] sizes) {
            var device = com.mojang.blaze3d.systems.RenderSystem.getDevice();
            texture = device.createTexture(() -> "Vantage " + name, com.mojang.blaze3d.textures.GpuTexture.USAGE_COPY_DST | com.mojang.blaze3d.textures.GpuTexture.USAGE_TEXTURE_BINDING,
                    com.mojang.blaze3d.textures.TextureFormat.RGBA8, sizes[0].getWidth(), sizes[0].getHeight(), 1, sizes.length);
            textureView = device.createTextureView(texture);
            sampler = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(com.mojang.blaze3d.textures.FilterMode.LINEAR, true);
            write(sizes);
        }

        boolean fits(com.mojang.blaze3d.platform.NativeImage[] sizes) { return texture.getMipLevels() == sizes.length && texture.getWidth(0) == sizes[0].getWidth() && texture.getHeight(0) == sizes[0].getHeight(); }

        void write(com.mojang.blaze3d.platform.NativeImage[] sizes) {
            var enc = com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder();
            for (int i = 0; i < sizes.length; i++) {
                enc.writeToTexture(texture, sizes[i], i, 0, 0, 0, sizes[i].getWidth(), sizes[i].getHeight(), 0, 0);
                sizes[i].close();
            }
        }
    }

    /** Writes a small image into a texture at (x, y), leaving the rest of it as it is. Render thread only. */
    public static void writeRegion(net.minecraft.client.renderer.texture.DynamicTexture tex, com.mojang.blaze3d.platform.NativeImage part, int x, int y) {
        com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().writeToTexture(tex.getTexture(), part, 0, 0, x, y, part.getWidth(), part.getHeight(), 0, 0);
    }

    public void pop() { raw.pose().popMatrix(); }

    /** An item's icon, 16 x 16, at (x, y). */
    public void item(net.minecraft.world.item.ItemStack stack, int x, int y) { raw.renderItem(stack, x, y); }

    /** A player's face (with the hat layer), size x size, at (x, y). */
    public void face(net.minecraft.world.entity.player.PlayerSkin skin, int x, int y, int size) { net.minecraft.client.gui.components.PlayerFaceRenderer.draw(raw, skin, x, y, size); }

    /**
     * A standing player in this skin and its cape, as tall as fits in (x, y, w, h), turned by {@code turn} degrees: 0 faces you, 180
     * shows the cape, or an elytra with {@code wings}. back: the Vantage wings, or null. Works without a world. The game draws it on top of the box, not through a scaled or moved drawing space, so
     * the corners are worked out here.
     */
    public void player(net.minecraft.world.entity.player.PlayerSkin skin, float turn, boolean wings, vantage.badge.Wings.Worn back, int x, int y, int w, int h) {
        player(skin, turn, wings, back, x, y, w, h, 15, false);
    }

    /** The same in less light (15 is full, 0 the darkest), or see-through. */
    public void player(net.minecraft.world.entity.player.PlayerSkin skin, float turn, boolean wings, vantage.badge.Wings.Worn back, int x, int y, int w, int h, int light, boolean ghost) {
        player(skin, turn, wings, back, x, y, w, h, light, ghost, 2.25f, 0.95f);
    }

    /** Head and chest, looking a little to the side, filling the box from its bottom. */
    public void bust(net.minecraft.world.entity.player.PlayerSkin skin, float turn, int x, int y, int w, int h) { player(skin, turn, false, null, x, y, w, h, 15, false, 1.24f, 1.42f); }

    /** tall: how many blocks fit in the box's height; mid: which height of the player is in its middle. */
    private void player(net.minecraft.world.entity.player.PlayerSkin skin, float turn, boolean wings, vantage.badge.Wings.Worn back, int x, int y, int w, int h, int light, boolean ghost, float tall, float mid) {
        var state = new net.minecraft.client.renderer.entity.state.AvatarRenderState();
        state.entityType = net.minecraft.world.entity.EntityType.PLAYER;
        state.skin = skin;
        ((vantage.badge.Wings.Wearer) state).vantage$wings(back);
        ((vantage.badge.CapeWave.Wearer) state).vantage$waves(light == 15 && vantage.remote.Live.waving());
        state.bodyRot = 180 + turn;
        state.scale = state.ageScale = 1;
        state.boundingBoxWidth = 0.6f;
        state.boundingBoxHeight = 1.8f;
        state.lightCoords = light << 20 | light << 4;
        state.isInvisible = ghost;
        state.ageInTicks = net.minecraft.util.Util.getMillis() % 3_600_000L / 50f;
        state.showHat = state.showJacket = state.showLeftPants = state.showRightPants = state.showLeftSleeve = state.showRightSleeve = state.showCape = true;
        if (wings) {
            state.chestEquipment = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ELYTRA);
            state.elytraRotX = 0.2617994f;   // folded, like on a player standing still
            state.elytraRotZ = -0.2617994f;
        }
        state.capeLean = 6 + 3 * (float) Math.sin(state.ageInTicks * 0.06);
        float[] a = new float[2], b = new float[2];
        toGui(x, y, a);
        toGui(x + w, y + h, b);
        var tilt = new org.joml.Quaternionf().rotateX((float) Math.toRadians(-6));
        raw.submitEntityRenderState(state, (b[1] - a[1]) / tall, new org.joml.Vector3f(0, mid, 0), new org.joml.Quaternionf().rotateZ((float) Math.PI).mul(tilt), tilt,
                Math.round(a[0]), Math.round(a[1]), Math.round(b[0]), Math.round(b[1]));
    }
}
