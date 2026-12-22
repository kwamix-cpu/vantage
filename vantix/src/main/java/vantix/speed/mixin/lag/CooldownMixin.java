package vantix.speed.mixin.lag;

import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ServerItemCooldowns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import vantix.speed.Lag;

@Mixin(ItemCooldowns.class)
abstract class CooldownMixin {
    @ModifyVariable(method = "addCooldown(Lnet/minecraft/resources/Identifier;I)V", at = @At("HEAD"), argsOnly = true)
    private int vantix$shorter(int time) { return (Object) this instanceof ServerItemCooldowns ? Lag.ticks(time) : time; }
}
