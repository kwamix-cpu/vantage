/*
 * Part of the build of Animatium that Vantage ships. It stands in for the settings library Animatium normally needs.
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
 * License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any
 * later version. It comes without any warranty. See the LICENSE file for the full terms.
 */
package org.visuals.legacy.animatium.settings;

import net.minecraft.network.chat.Component;

import java.awt.Color;
import java.util.Locale;

public final class ColorControllerBuilder extends ControllerBuilder<Color> {
    private static final String[] CHANNELS = {"Red", "Green", "Blue", "Opacity"};

    private boolean alpha;

    private ColorControllerBuilder(Option<Color> option) {
        super(option);
    }

    public static ColorControllerBuilder create(Option<Color> option) {
        return new ColorControllerBuilder(option);
    }

    public ColorControllerBuilder allowAlpha(boolean alpha) {
        this.alpha = alpha;
        return this;
    }

    @Override
    public Component value() {
        return Component.literal(String.format(Locale.ROOT, "#%06X", this.option.get().getRGB() & 0xFFFFFF));
    }

    @Override
    public int sliders() {
        return this.alpha ? 4 : 3;
    }

    private int[] channels() {
        final Color color = this.option.get();
        return new int[]{color.getRed(), color.getGreen(), color.getBlue(), color.getAlpha()};
    }

    @Override
    public double slider(int index) {
        return this.channels()[index] / 255.0;
    }

    @Override
    public void slide(int index, double position) {
        final int[] channels = this.channels();
        channels[index] = (int) Math.round(clamp(position) * 255);
        this.option.set(new Color(channels[0], channels[1], channels[2], channels[3]));
    }

    @Override
    public Component sliderLabel(int index) {
        return Component.literal(CHANNELS[index] + " " + this.channels()[index]);
    }
}
