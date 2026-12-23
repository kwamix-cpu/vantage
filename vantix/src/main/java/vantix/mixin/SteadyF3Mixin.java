package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.config.Looks;
import vantix.hud.KeptEntry;

import java.util.Collection;
import java.util.List;

/** The F3 text is worked out only as often as you picked and shown again in between. */
@Mixin(DebugScreenOverlay.class)
public abstract class SteadyF3Mixin {
    @Unique private boolean vantix$again;
    @Unique private int vantix$made;
    @Unique private List<Identifier> vantix$shown = List.of();
    @Unique private List<String> vantix$left = List.of(), vantix$right = List.of();

    @ModifyExpressionValue(method = {"extractRenderState", "render"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/debug/DebugScreenEntryList;getCurrentlyEnabled()Ljava/util/Collection;"))
    private Collection<Identifier> vantix$when(Collection<Identifier> shown) {
        Minecraft mc = Minecraft.getInstance();
        int now = mc.player == null ? 0 : mc.player.tickCount, since = now - vantix$made;
        vantix$again = Looks.Screen.STEADY_F3.on() && mc.player != null && since >= 0 && since < Looks.Screen.F3_TICKS.i() && vantix$shown.equals(List.copyOf(shown));
        if (!vantix$again) {
            vantix$made = now;
            vantix$shown = List.copyOf(shown);
        }
        return shown;
    }

    @ModifyExpressionValue(method = {"extractRenderState", "render"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/debug/DebugScreenEntries;getEntry(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/gui/components/debug/DebugScreenEntry;"))
    private @Nullable DebugScreenEntry vantix$skip(@Nullable DebugScreenEntry entry) {
        return vantix$again || entry == null ? null : Looks.Screen.STEADY_F3.on() ? entry : KeptEntry.of(entry);
    }

    @Inject(method = {"extractLines", "renderLines"}, at = @At("HEAD"))
    private void vantix$lines(CallbackInfo ci, @Local(argsOnly = true) List<String> lines, @Local(argsOnly = true) boolean left) {
        if (vantix$again) {
            lines.clear();
            lines.addAll(left ? vantix$left : vantix$right);
        } else if (left) vantix$left = List.copyOf(lines);
        else vantix$right = List.copyOf(lines);
    }
}
