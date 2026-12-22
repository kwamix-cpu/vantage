/*
 * Part of the build of Animatium that Vantage ships. It stands in for the settings library Animatium normally needs.
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
 * License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any
 * later version. It comes without any warranty. See the LICENSE file for the full terms.
 */
package org.visuals.legacy.animatium.settings;

import net.minecraft.network.chat.Component;

public final class IntegerSliderControllerBuilder extends ControllerBuilder<Integer> {
    private int min;
    private int max = 1;
    private int step = 1;

    private IntegerSliderControllerBuilder(Option<Integer> option) {
        super(option);
    }

    public static IntegerSliderControllerBuilder create(Option<Integer> option) {
        return new IntegerSliderControllerBuilder(option);
    }

    public IntegerSliderControllerBuilder range(int min, int max) {
        this.min = min;
        this.max = max;
        return this;
    }

    public IntegerSliderControllerBuilder step(int step) {
        this.step = step;
        return this;
    }

    @Override
    public Component value() {
        return Component.literal(Integer.toString(this.option.get()));
    }

    @Override
    public int sliders() {
        return 1;
    }

    @Override
    public double slider(int index) {
        return clamp((this.option.get() - this.min) / (double) (this.max - this.min));
    }

    @Override
    public void slide(int index, double position) {
        final long steps = Math.round(clamp(position) * (this.max - this.min) / this.step);
        this.option.set((int) Math.min(this.max, this.min + steps * this.step));
    }
}
