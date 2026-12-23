package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.HashMap;
import java.util.Map;

/** The game puts the name of a villager's textures together again for every villager in every frame. Here each is made once. */
@Mixin(VillagerProfessionLayer.class)
public abstract class VillagerLooksMixin {
    @Unique private final Map<String, Map<Identifier, Identifier>> vantix$textures = new HashMap<>();

    @WrapMethod(method = "getIdentifier(Ljava/lang/String;Lnet/minecraft/resources/Identifier;)Lnet/minecraft/resources/Identifier;")
    private Identifier vantix$texture(String part, Identifier look, Operation<Identifier> make) {
        return vantix$textures.computeIfAbsent(part, p -> new HashMap<>()).computeIfAbsent(look, l -> make.call(part, l));
    }
}
