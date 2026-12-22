/*
 * Part of the build of Animatium that Vantage ships. It stands in for the settings library Animatium normally needs.
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
 * License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any
 * later version. It comes without any warranty. See the LICENSE file for the full terms.
 */
package org.visuals.legacy.animatium.settings;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public final class YetAnotherConfigLib {
    private final Builder builder;

    private YetAnotherConfigLib(Builder builder) {
        this.builder = builder;
    }

    public static <T> YetAnotherConfigLib create(ConfigClassHandler<T> handler, Setup<T> setup) {
        return new YetAnotherConfigLib(setup.build(handler.defaults(), handler.instance(), new Builder()));
    }

    public Screen generateScreen(Screen parent) {
        return new SettingsScreen(parent, this.builder.title, List.copyOf(this.builder.categories), this.builder.save);
    }

    @FunctionalInterface
    public interface Setup<T> {
        Builder build(T defaults, T config, Builder builder);
    }

    public static final class Builder {
        private final List<ConfigCategory> categories = new ArrayList<>();
        private Component title = Component.empty();
        private Runnable save = () -> {
        };

        public Builder title(Component title) {
            this.title = title;
            return this;
        }

        public Builder category(ConfigCategory category) {
            this.categories.add(category);
            return this;
        }

        public Builder save(Runnable save) {
            this.save = save;
            return this;
        }
    }
}
