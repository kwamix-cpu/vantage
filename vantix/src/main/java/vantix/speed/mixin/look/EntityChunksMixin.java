package vantix.speed.mixin.look;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.speed.KeptMap;

/** Which chunks have their entities loaded and running. */
@Mixin(PersistentEntitySectionManager.class)
abstract class EntityChunksMixin {
    @ModifyExpressionValue(method = "<init>", at = @At(value = "NEW", target = "()Lit/unimi/dsi/fastutil/longs/Long2ObjectOpenHashMap;"))
    private Long2ObjectOpenHashMap<?> vantix$kept(Long2ObjectOpenHashMap<?> map) { return new KeptMap<>(); }
}
