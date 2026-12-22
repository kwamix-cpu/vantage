package vantix.mixin.world;

import net.minecraft.server.level.ThreadedLevelLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantix.world.gen.Steps;
import vantix.world.gen.Turns;

/** Every world has one of these, and every step of making a chunk can reach it. */
@Mixin(ThreadedLevelLightEngine.class)
public abstract class TurnsMixin implements Steps.Holder {
    @Unique private final Turns vantix$turns = new Turns();

    @Override public Turns vantix$turns() { return vantix$turns; }
}
