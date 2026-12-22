/*
 * Part of the build of Animatium that Vantage ships. It stands in for the settings library Animatium normally needs.
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
 * License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any
 * later version. It comes without any warranty. See the LICENSE file for the full terms.
 */
package org.visuals.legacy.animatium.settings;

import net.minecraft.network.chat.Component;

import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** One setting. A change applies at once and tells the listener, and the file is saved when the screen closes. */
public final class Option<T> {
    private final Component name;
    private final Binding<T> binding;
    private final BiConsumer<Option<T>, T> listener;
    private final ControllerBuilder<T> controller;

    private Option(Builder<T> builder) {
        this.name = builder.name;
        this.binding = builder.binding;
        this.listener = builder.listener;
        this.controller = builder.controller.apply(this);
    }

    public static <T> Builder<T> createBuilder() {
        return new Builder<>();
    }

    public Component name() {
        return this.name;
    }

    public ControllerBuilder<T> controller() {
        return this.controller;
    }

    public T get() {
        return this.binding.getter().get();
    }

    public void set(T value) {
        if (Objects.equals(this.get(), value)) return;
        this.binding.setter().accept(value);
        if (this.listener != null) this.listener.accept(this, value);
    }

    public boolean changed() {
        return !Objects.equals(this.get(), this.binding.defaultValue());
    }

    public void reset() {
        this.set(this.binding.defaultValue());
    }

    public static final class Builder<T> {
        private Component name = Component.empty();
        private Binding<T> binding;
        private BiConsumer<Option<T>, T> listener;
        private Function<Option<T>, ControllerBuilder<T>> controller;

        public Builder<T> name(Component name) {
            this.name = name;
            return this;
        }

        public Builder<T> description(OptionDescription description) {
            return this;
        }

        public Builder<T> controller(Function<Option<T>, ControllerBuilder<T>> controller) {
            this.controller = controller;
            return this;
        }

        public Builder<T> listener(BiConsumer<Option<T>, T> listener) {
            this.listener = listener;
            return this;
        }

        public Builder<T> stateManager(StateManager<T> state) {
            return this.binding(state.binding());
        }

        public Builder<T> binding(Binding<T> binding) {
            this.binding = binding;
            return this;
        }

        public Option<T> build() {
            return new Option<>(this);
        }
    }
}
