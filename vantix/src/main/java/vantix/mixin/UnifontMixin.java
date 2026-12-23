package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.font.providers.UnihexProvider;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import vantix.text.Unifont;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/** See {@link Unifont}. */
@Mixin(UnihexProvider.Definition.class)
public abstract class UnifontMixin {
    @Shadow @Final private List<?> sizeOverrides;

    @WrapOperation(method = "load", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/font/providers/UnihexProvider$Definition;loadData(Ljava/io/InputStream;)Lnet/minecraft/client/gui/font/providers/UnihexProvider;"))
    private UnihexProvider vantix$once(UnihexProvider.Definition self, InputStream in, Operation<UnihexProvider> read) throws IOException {
        byte[] file = in.readAllBytes();
        Unifont.Key key = Unifont.key(file, sizeOverrides);
        UnihexProvider p = Unifont.get(key);
        if (p == null) Unifont.put(key, p = read.call(self, new ByteArrayInputStream(file)));
        return p;
    }
}
