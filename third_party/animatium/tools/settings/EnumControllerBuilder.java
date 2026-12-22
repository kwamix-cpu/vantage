/*
 * Part of the build of Animatium that Vantage ships. It stands in for the settings library Animatium normally needs.
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
 * License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any
 * later version. It comes without any warranty. See the LICENSE file for the full terms.
 */
package org.visuals.legacy.animatium.settings;

import net.minecraft.network.chat.Component;

import java.util.function.Function;

public final class EnumControllerBuilder<T extends Enum<T>> extends ControllerBuilder<T> {
    private T[] values;
    private Function<T, Component> format = value -> Component.literal(value.name());

    private EnumControllerBuilder(Option<T> option) {
        super(option);
    }

    public static <T extends Enum<T>> EnumControllerBuilder<T> create(Option<T> option) {
        return new EnumControllerBuilder<>(option);
    }

    public EnumControllerBuilder<T> enumClass(Class<T> type) {
        this.values = type.getEnumConstants();
        return this;
    }

    public EnumControllerBuilder<T> formatValue(Function<T, Component> format) {
        this.format = format;
        return this;
    }

    @Override
    public Component value() {
        return this.format.apply(this.option.get());
    }

    @Override
    public void click(int direction) {
        this.option.set(this.values[Math.floorMod(this.option.get().ordinal() + direction, this.values.length)]);
    }
}
