package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.objects.ObjectCollection;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Predicate;

/** The lists a frame collects its draws in were thrown away as soon as one frame had none, and made again for the next. They stay, unless there are very many. */
@Mixin(SubmitNodeStorage.class)
public abstract class SubmitKeepMixin {
    @Unique private static final int vantix$MANY = 64;

    @WrapOperation(method = "drainPhases", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/objects/ObjectCollection;removeIf(Ljava/util/function/Predicate;)Z"))
    private boolean vantix$keep(ObjectCollection<SubmitNodeCollection> all, Predicate<SubmitNodeCollection> use, Operation<Boolean> remove) {
        if (all.size() > vantix$MANY) return remove.call(all, use);
        for (SubmitNodeCollection c : all) use.test(c);
        return false;
    }
}
