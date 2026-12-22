package vantix.speed.mixin.look;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.core.Holder;
import net.minecraft.tags.TagKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.speed.TagSet;

import java.util.Set;

@Mixin(Holder.Reference.class)
abstract class HolderTagsMixin<T> {
    @ModifyExpressionValue(method = "bindTags", at = @At(value = "INVOKE", target = "Ljava/util/Set;copyOf(Ljava/util/Collection;)Ljava/util/Set;"))
    private Set<TagKey<T>> vantix$quick(Set<TagKey<T>> tags) { return new TagSet<>(tags); }
}
