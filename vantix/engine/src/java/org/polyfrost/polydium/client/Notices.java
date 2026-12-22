package org.polyfrost.polydium.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;

/** Shows Polydium's warnings as Minecraft toasts, in place of OneConfig's notifications. */
public final class Notices {
    private Notices() {
    }

    public static Notices info(String title, String message, float millis) {
        SystemToast.add(Minecraft.getInstance()/*? if >= 26.2 {*/.gui.toastManager()/*?} else {*//*.getToastManager()*//*?}*/, new SystemToast.SystemToastId((long) millis), Component.literal(title), Component.literal(message));
        return null;
    }
}
