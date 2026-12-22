/*
 * Part of the build of Animatium that Vantage ships. It stands in for the settings library Animatium normally needs.
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
 * License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any
 * later version. It comes without any warranty. See the LICENSE file for the full terms.
 */
package org.visuals.legacy.animatium.settings;

import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** One tab: options without a group first, then its groups. */
public record ConfigCategory(Component name, List<Option<?>> options, List<OptionGroup> groups) {
    public static Builder createBuilder() {
        return new Builder();
    }

    public static final class Builder implements OptionAddable {
        private final List<Option<?>> options = new ArrayList<>();
        private final List<OptionGroup> groups = new ArrayList<>();
        private Component name = Component.empty();

        public Builder name(Component name) {
            this.name = name;
            return this;
        }

        @Override
        public Builder option(Option<?> option) {
            this.options.add(option);
            return this;
        }

        public Builder group(OptionGroup group) {
            this.groups.add(group);
            return this;
        }

        public ConfigCategory build() {
            return new ConfigCategory(this.name, List.copyOf(this.options), List.copyOf(this.groups));
        }
    }
}
