/*
 * Part of the build of Animatium that Vantage ships. It stands in for the settings library Animatium normally needs.
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
 * License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any
 * later version. It comes without any warranty. See the LICENSE file for the full terms.
 */
package org.visuals.legacy.animatium.settings;

import net.minecraft.network.chat.Component;

/** How an option is shown and changed. A click steps it; one with a {@link #slider} is dragged instead. */
public abstract class ControllerBuilder<T> {
    protected final Option<T> option;

    protected ControllerBuilder(Option<T> option) {
        this.option = option;
    }

    public abstract Component value();

    public void click(int direction) {
    }

    /** How many sliders it has: a color has one for each channel. */
    public int sliders() {
        return 0;
    }

    /** Where slider {@code index} stands, from 0 to 1. */
    public double slider(int index) {
        return 0;
    }

    public void slide(int index, double position) {
    }

    public Component sliderLabel(int index) {
        return this.value();
    }

    protected static double clamp(double value) {
        return Math.max(0, Math.min(1, value));
    }
}
