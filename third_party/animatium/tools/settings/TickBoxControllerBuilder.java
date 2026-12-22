/*
 * Part of the build of Animatium that Vantage ships. It stands in for the settings library Animatium normally needs.
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
 * License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any
 * later version. It comes without any warranty. See the LICENSE file for the full terms.
 */
package org.visuals.legacy.animatium.settings;

import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public final class TickBoxControllerBuilder extends ControllerBuilder<Boolean> {
    private TickBoxControllerBuilder(Option<Boolean> option) {
        super(option);
    }

    public static TickBoxControllerBuilder create(Option<Boolean> option) {
        return new TickBoxControllerBuilder(option);
    }

    @Override
    public Component value() {
        return this.option.get() ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF;
    }

    @Override
    public void click(int direction) {
        this.option.set(!this.option.get());
    }
}
