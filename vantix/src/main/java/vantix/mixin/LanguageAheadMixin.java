package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.client.resources.language.LanguageInfo;
import net.minecraft.client.resources.language.LanguageManager;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Stream;

/** The game reads all translations on its main thread at the end of loading. Here they're read beside the other files, and only put in place then. */
@Mixin(LanguageManager.class)
public abstract class LanguageAheadMixin implements ResourceManagerReloadListener {
    @Shadow private String currentCode;
    @Unique private Ahead vantix$ahead;

    @Shadow private static Map<String, LanguageInfo> extractLanguages(Stream<PackResources> packs) { throw new AssertionError(); }

    /** What was read, and for which languages. */
    @Unique private record Ahead(Map<String, LanguageInfo> all, List<String> codes, boolean rightToLeft, ClientLanguage lines) {}

    @Override public CompletableFuture<Void> reload(SharedState now, Executor beside, PreparationBarrier barrier, Executor main) {
        ResourceManager files = now.resourceManager();
        String code = currentCode;
        return CompletableFuture.supplyAsync(() -> vantix$read(files, code), beside).thenCompose(barrier::wait).thenAcceptAsync(read -> {
            vantix$ahead = read;
            try {
                onResourceManagerReload(files);
            } finally {
                vantix$ahead = null;
            }
        }, main);
    }

    /** The same steps as the game's. If it goes wrong the game does it itself, and fails where it would have. */
    @Unique private static Ahead vantix$read(ResourceManager files, String code) {
        try {
            Map<String, LanguageInfo> all = extractLanguages(files.listPacks());
            LanguageInfo mine = code.equals("en_us") ? null : all.get(code);
            List<String> codes = mine == null ? List.of("en_us") : List.of("en_us", code);
            boolean rightToLeft = mine != null && mine.bidirectional();
            return new Ahead(all, codes, rightToLeft, ClientLanguage.loadFrom(files, codes, rightToLeft));
        } catch (RuntimeException e) {
            return null;
        }
    }

    @WrapOperation(method = "onResourceManagerReload", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/language/LanguageManager;extractLanguages(Ljava/util/stream/Stream;)Ljava/util/Map;"))
    private Map<String, LanguageInfo> vantix$all(Stream<PackResources> packs, Operation<Map<String, LanguageInfo>> read) {
        return vantix$ahead != null ? vantix$ahead.all : read.call(packs);
    }

    @WrapOperation(method = "onResourceManagerReload", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/language/ClientLanguage;loadFrom(Lnet/minecraft/server/packs/resources/ResourceManager;Ljava/util/List;Z)Lnet/minecraft/client/resources/language/ClientLanguage;"))
    private ClientLanguage vantix$lines(ResourceManager files, List<String> codes, boolean rightToLeft, Operation<ClientLanguage> read) {
        Ahead a = vantix$ahead;
        // the language can have been changed since
        return a != null && a.codes.equals(codes) && a.rightToLeft == rightToLeft ? a.lines : read.call(files, codes, rightToLeft);
    }
}
