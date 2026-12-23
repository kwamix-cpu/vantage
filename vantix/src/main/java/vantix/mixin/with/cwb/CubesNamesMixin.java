package vantix.mixin.with.cwb;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.Locale;

/** What Cubes Without Borders calls windowed on Windows fills the whole screen too, so the name says what it's for. A text that's in no language file shows as it is. */
@Pseudo
@Mixin(targets = "dev.kirant.cwb.util.Components", remap = false)
public abstract class CubesNamesMixin {
    @ModifyVariable(method = "translatable", at = @At("HEAD"), argsOnly = true, require = 0, remap = false)
    private static String vantix$name(String key) {
        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows")) return key;
        return switch (key) {
            case "cwb.fullscreenMode.windowed" -> "Compatible borderless";
            case "cwb.options.windowedFullscreenType" -> "Compatible borderless type";
            case "cwb.options.windowedFullscreenType.tooltip" -> "How the game fills the screen when Fullscreen is set to Compatible borderless";
            case "cwb.options.fullscreenMode.tooltip.windows" -> "Exclusive gives the game the screen to itself, for the least delay. Going to another window takes longer.\n\n"
                    + "Borderless is almost as fast and lets other windows go over the game.\n\n"
                    + "Compatible borderless is for when Borderless goes black or blinks as you switch windows. It has more delay and may cost FPS.";
            default -> key;
        };
    }
}
