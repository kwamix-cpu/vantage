package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.components.debug.DebugScreenEntryList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Many parts of the game ask in every frame if their F3 line is on, and each time the whole list was walked. A set answers at once. */
@Mixin(DebugScreenEntryList.class)
public abstract class DebugListMixin {
    @Shadow private long currentlyEnabledVersion;
    @Unique private Set<Object> vantix$on;
    @Unique private long vantix$version;

    @WrapOperation(method = "isCurrentlyEnabled", at = @At(value = "INVOKE", target = "Ljava/util/List;contains(Ljava/lang/Object;)Z"))
    private boolean vantix$isOn(List<Object> list, Object line, Operation<Boolean> walk) {
        Set<Object> on = vantix$on;
        if (on == null || vantix$version != currentlyEnabledVersion) {
            vantix$on = on = new HashSet<>(list);
            vantix$version = currentlyEnabledVersion;
        }
        return on.contains(line);
    }
}
