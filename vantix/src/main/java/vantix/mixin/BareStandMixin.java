package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.Set;

/** An armor stand with nothing on it, as servers use for floating text, was posed a second time for armor and items it doesn't have. */
@Mixin(LivingEntityRenderer.class)
public abstract class BareStandMixin {
    @Unique private static final Set<Class<?>> vantix$dress = Set.of(HumanoidArmorLayer.class, ItemInHandLayer.class, WingsLayer.class, CustomHeadLayer.class);
    @Shadow @Final protected List<RenderLayer<?, ?>> layers;
    /** How many layers were looked at, and whether all of them only draw what the stand wears or holds. */
    @Unique private int vantix$looked = -1;
    @Unique private boolean vantix$onlyDress;

    @ModifyReturnValue(method = "shouldRenderLayers", at = @At("RETURN"))
    private boolean vantix$worn(boolean draw, @Local(argsOnly = true) LivingEntityRenderState state) {
        if (!draw || !(state instanceof ArmorStandRenderState s) || (Object) getClass() != ArmorStandRenderer.class) return draw;
        if (vantix$looked != layers.size()) {
            vantix$looked = layers.size();
            vantix$onlyDress = layers.stream().allMatch(l -> vantix$dress.contains(l.getClass()));
        }
        return !(vantix$onlyDress && s.headEquipment.isEmpty() && s.chestEquipment.isEmpty() && s.legsEquipment.isEmpty() && s.feetEquipment.isEmpty()
                && s.rightHandItemState.isEmpty() && s.leftHandItemState.isEmpty() && s.headItem.isEmpty() && s.wornHeadType == null);
    }
}
