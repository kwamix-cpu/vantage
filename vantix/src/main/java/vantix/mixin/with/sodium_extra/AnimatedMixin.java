package vantix.mixin.with.sodium_extra;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantix.perf.Performance;

import java.util.HashMap;
import java.util.Map;

/** Sodium Extra goes through all its lists for every moving picture in every tick, to see whether you turned it off. That's looked up once a second. */
@Mixin(value = TextureAtlas.class, priority = 1200)
public abstract class AnimatedMixin {
    @Unique private final Map<Identifier, Boolean> vantix$moves = new HashMap<>();
    @Unique private int vantix$when;

    @Dynamic("Sodium Extra adds it, under one of these names")
    @WrapMethod(method = {"sodium_extra$shouldAnimate", "shouldAnimate"}, require = 0, remap = false)
    private boolean vantix$known(Identifier name, Operation<Boolean> look) {
        if (name == null) return look.call((Object) null);
        if (Performance.ticks() - vantix$when >= 20) {
            vantix$when = Performance.ticks();
            vantix$moves.clear();
        }
        Boolean moves = vantix$moves.get(name);
        if (moves == null) vantix$moves.put(name, moves = look.call(name));
        return moves;
    }
}
