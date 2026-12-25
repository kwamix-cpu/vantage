package vantage.remote;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import vantage.config.Prefs;

/** The owner's sound packs: the game's own sounds, picked for your hits, crits and kills. */
public final class SoundPacks {
    private SoundPacks() {}

    private static JsonObject pack() { return Live.byId("sounds", Prefs.Community.SOUND_PACK.get()); }

    /** Plays the pack's sound for this hit; false when you have none, so the normal sound plays. */
    public static boolean hit(boolean crit) {
        JsonObject p = pack();
        if (p == null) return false;
        String id = Live.str(p, crit ? "crit" : "hit");
        return play(p, id.isEmpty() ? Live.str(p, "hit") : id);
    }

    static void kill() {
        JsonObject p = pack();
        if (p != null) play(p, Live.str(p, "kill"));
    }

    public static boolean play(JsonObject p, String id) {
        Identifier key = id.isEmpty() ? null : Identifier.tryParse(id);
        if (key == null) return false;
        long pitch = Live.num(p, "pitch");
        try {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(key),
                    pitch <= 0 ? 1f : Math.max(0.5f, Math.min(2f, pitch / 100f))));
            return true;
        } catch (RuntimeException e) {
            vantage.Vantage.LOG.debug("sound pack sound failed", e);
            return false;
        }
    }
}
