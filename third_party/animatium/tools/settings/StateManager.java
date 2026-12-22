/*
 * Part of the build of Animatium that Vantage ships. It stands in for the settings library Animatium normally needs.
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
 * License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any
 * later version. It comes without any warranty. See the LICENSE file for the full terms.
 */
package org.visuals.legacy.animatium.settings;

/** Every option applies as soon as it changes here, so this only carries the binding. */
public record StateManager<T>(Binding<T> binding) {
    public static <T> StateManager<T> createInstant(Binding<T> binding) {
        return new StateManager<>(binding);
    }
}
