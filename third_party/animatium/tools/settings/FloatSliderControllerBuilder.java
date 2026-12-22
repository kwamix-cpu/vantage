/*
 * Part of the build of Animatium that Vantage ships. It stands in for the settings library Animatium normally needs.
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
 * License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any
 * later version. It comes without any warranty. See the LICENSE file for the full terms.
 */
package org.visuals.legacy.animatium.settings;

import net.minecraft.network.chat.Component;

import java.util.Locale;

public class FloatSliderControllerBuilder extends ControllerBuilder<Float> {
    private float min;
    private float max = 1;
    private float step = 0.1F;

    protected FloatSliderControllerBuilder(Option<Float> option) {
        super(option);
    }

    public static FloatSliderControllerBuilder create(Option<Float> option) {
        return new FloatSliderControllerBuilder(option);
    }

    public FloatSliderControllerBuilder range(float min, float max) {
        this.min = min;
        this.max = max;
        return this;
    }

    public FloatSliderControllerBuilder step(float step) {
        this.step = step;
        return this;
    }

    @Override
    public Component value() {
        return Component.literal(String.format(Locale.ROOT, "%.2f", this.option.get()));
    }

    @Override
    public int sliders() {
        return 1;
    }

    @Override
    public double slider(int index) {
        return clamp((this.option.get() - this.min) / (this.max - this.min));
    }

    @Override
    public void slide(int index, double position) {
        final long steps = Math.round(clamp(position) * (this.max - this.min) / this.step);
        this.option.set(Math.min(this.max, Math.round((this.min + steps * this.step) * 100) / 100F));
    }
}
