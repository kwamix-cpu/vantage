/*
 * Part of the build of Animatium that Vantage ships. It stands in for the settings library Animatium normally needs.
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
 * License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any
 * later version. It comes without any warranty. See the LICENSE file for the full terms.
 */
package org.visuals.legacy.animatium.settings;

/** Animatium's free number fields (the held item offsets), as a slider wide enough to be useful. */
public final class FloatFieldControllerBuilder extends FloatSliderControllerBuilder {
    private FloatFieldControllerBuilder(Option<Float> option) {
        super(option);
        this.range(-2, 2).step(0.05F);
    }

    public static FloatFieldControllerBuilder create(Option<Float> option) {
        return new FloatFieldControllerBuilder(option);
    }
}
