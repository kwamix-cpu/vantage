/*
 * Part of the build of Animatium that Vantage ships. It stands in for the settings library Animatium normally needs.
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
 * License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any
 * later version. It comes without any warranty. See the LICENSE file for the full terms.
 */
package org.visuals.legacy.animatium.settings;

import java.util.function.Function;

/** Holds the config in use and loads or saves it. */
public final class ConfigClassHandler<T> {
    private final Class<T> type;
    private final GsonConfigSerializerBuilder<T> serializer;
    private final T defaults;
    private T instance;

    private ConfigClassHandler(Builder<T> builder) {
        this.type = builder.type;
        this.defaults = this.create();
        this.instance = this.create();
        this.serializer = builder.serializer.apply(this);
    }

    public static <T> Builder<T> createBuilder(Class<T> type) {
        return new Builder<>(type);
    }

    private T create() {
        try {
            return this.type.getDeclaredConstructor().newInstance();
        } catch (final ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not create " + this.type.getName(), exception);
        }
    }

    public T instance() {
        return this.instance;
    }

    public T defaults() {
        return this.defaults;
    }

    public void load() {
        final T loaded = this.create();
        this.serializer.load(loaded);
        this.instance = loaded;
    }

    public void save() {
        this.serializer.save(this.instance);
    }

    public static final class Builder<T> {
        private final Class<T> type;
        private Function<ConfigClassHandler<T>, GsonConfigSerializerBuilder<T>> serializer;

        private Builder(Class<T> type) {
            this.type = type;
        }

        public Builder<T> serializer(Function<ConfigClassHandler<T>, GsonConfigSerializerBuilder<T>> serializer) {
            this.serializer = serializer;
            return this;
        }

        public ConfigClassHandler<T> build() {
            return new ConfigClassHandler<>(this);
        }
    }
}
