package org.polyfrost.polydium.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import org.polyfrost.polydium.client.perf.PerfClock;
import org.polyfrost.polydium.client.perf.gpuprofile.GpuProfileCommand;
import org.polyfrost.polydium.client.perf.gpuprofile.GpuProfileFlag;
import org.polyfrost.polydium.early.LunarGuard;

public final class PolydiumClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        LunarGuard.check();
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            PerfClock.tick += 1;
            VulkanPrompt.tick(mc);
        });
        PolydiumConfig.INSTANCE.preload();
        if (GpuProfileFlag.ENABLED) GpuProfileCommand.register();
        //? if < 26.2
        /*org.polyfrost.polydium.vulkan.IrisVulkan.init();*/
    }
}
