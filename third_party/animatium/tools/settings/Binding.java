/*
 * Part of the build of Animatium that Vantage ships. It stands in for the settings library Animatium normally needs.
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
 * License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any
 * later version. It comes without any warranty. See the LICENSE file for the full terms.
 */
package org.visuals.legacy.animatium.settings;

import java.util.function.Consumer;
import java.util.function.Supplier;

/** Where an option's value lives, and its default. */
public record Binding<T>(T defaultValue, Supplier<T> getter, Consumer<T> setter) {
    public static <T> Binding<T> generic(T defaultValue, Supplier<T> getter, Consumer<T> setter) {
        return new Binding<>(defaultValue, getter, setter);
    }
}
