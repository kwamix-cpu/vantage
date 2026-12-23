package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.ShaderDefines;
import com.mojang.renderpearl.api.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.frontend.shaders.GlslCompiler;
import com.mojang.renderpearl.frontend.shaders.SPIRVModule;
import com.mojang.renderpearl.backend.api.SpvModule;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.shaderc.ShadercIncludeResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import vantix.draw.ShaderStore;

import java.nio.ByteBuffer;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** See {@link ShaderStore}. */
@Mixin(GlslCompiler.class)
public abstract class ShaderStoreMixin {
    @Unique private static final Pattern vantix$INCLUDE = Pattern.compile("#\\s*include\\s*[<\"]([^>\"\\n]+)[>\"]");

    @Shadow @Final private boolean isZeroToOne;
    @Shadow @Final private boolean shaderDrawParameters;

    @WrapMethod(method = "compileToSpv")
    private SpvModule vantix$kept(String file, String text, ShaderType type, ShaderDefines defines, ShaderSource from, Operation<SpvModule> translate) {
        Map<String, String> parts = new TreeMap<>();
        vantix$parts(text, from, parts);
        ShaderStore store = ShaderStore.game();
        ByteBuffer name = ShaderStore.name(file, type, text, parts, isZeroToOne, shaderDrawParameters,
                RenderSystem.getDevice().getDeviceInfo().hintsAndWorkarounds().isExplicitDepthRequired(),
                new TreeMap<>(defines.values()), new TreeSet<>(defines.flags()));
        ByteBuffer kept = store.find(name);
        if (kept != null) return new SPIRVModule(kept, type);
        SpvModule made = translate.call(file, text, type, defines, from);
        store.keep(name, made.spv());
        return made;
    }

    /** The shared parts a shader is put together with, and theirs. */
    @Unique
    private static void vantix$parts(String text, ShaderSource from, Map<String, String> parts) {
        for (Matcher found = vantix$INCLUDE.matcher(text); found.find(); ) {
            String part = found.group(1);
            if (parts.containsKey(part)) continue;
            Identifier id = Identifier.tryParse(part);
            ShaderSource.CachedIncludeSource source = id == null ? null : from.getInclude(id);
            String inside = source == null ? "" : vantix$text(source.includeResultPtr());
            parts.put(part, inside);
            vantix$parts(inside, from, parts);
        }
    }

    /** Its end isn't marked, only its length is known. */
    @Unique
    private static String vantix$text(long include) {
        long text = MemoryUtil.memGetAddress(include + ShadercIncludeResult.CONTENT);
        int length = (int) MemoryUtil.memGetAddress(include + ShadercIncludeResult.CONTENT_LENGTH);
        return text == MemoryUtil.NULL || length <= 0 ? "" : MemoryUtil.memUTF8(text, length);
    }
}
