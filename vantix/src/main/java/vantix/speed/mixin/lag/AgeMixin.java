package vantix.speed.mixin.lag;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.AgeableMob;
import org.spongepowered.asm.mixin.Mixin;
import vantix.speed.Lag;

/** Babies growing up, and grown animals before they can breed again. */
@Mixin(AgeableMob.class)
abstract class AgeMixin {
    @WrapMethod(method = "aiStep")
    private void vantix$older(Operation<Void> game) {
        int extra = Lag.extra();
        AgeableMob me = (AgeableMob) (Object) this;
        if (extra == 0 || me.level().isClientSide()) {
            game.call();
            return;
        }
        int before = me.getAge();
        game.call();
        int now = me.getAge();
        if (now < 0 && now == before + 1) me.setAge(Math.min(0, now + extra));
        else if (now > 0 && now == before - 1) me.setAge(Math.max(0, now - extra));
    }
}
