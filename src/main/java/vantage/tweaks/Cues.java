package vantage.tweaks;

import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import vantage.combat.HitSounds;
import vantage.config.ChoiceOption;
import vantage.config.Extras;
import vantage.config.Settings;
import vantage.data.FightRecord;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;
import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.nio.file.Files;
import java.nio.file.Path;

/** A sound when a fight is won or lost (idea from OofMod): one of the game's, or your own file. */
public final class Cues {
    private Cues() {}

    public static void fight(int result) {
        if (!Extras.Cues.ENABLED.on()) return;
        if (result == FightRecord.WIN) play(Extras.Cues.KILL, "kill");
        else if (result == FightRecord.LOSS) play(Extras.Cues.DEATH, "death");
    }

    public static Path folder() { return Settings.dir().resolve("sounds"); }

    /** Plays one; returns false when "Your file" is picked and there's none yet. */
    public static boolean play(ChoiceOption o, String name) {
        if (o.i() < 9) {
            HitSounds.play(o.i(), 1f);
            return true;
        }
        Path ogg = folder().resolve(name + ".ogg"), wav = folder().resolve(name + ".wav");
        Path file = Files.exists(ogg) ? ogg : wav;
        if (!Files.exists(file)) return false;
        float volume = Extras.Cues.VOLUME.pct();
        Thread t = new Thread(() -> {
            try {
                file(file, volume);
            } catch (Throwable e) {
                vantage.Vantage.LOG.warn("Couldn't play " + file.getFileName(), e);
            }
        }, "Vantage sound");
        t.setDaemon(true);
        t.start();
        return true;
    }

    private static void file(Path file, float volume) throws Exception {
        try (AudioInputStream in = file.toString().endsWith(".ogg") ? ogg(file) : AudioSystem.getAudioInputStream(file.toFile())) {
            Clip clip = AudioSystem.getClip();
            clip.addLineListener(e -> { if (e.getType() == LineEvent.Type.STOP) clip.close(); });
            clip.open(in);
            if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN))
                ((FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN)).setValue((float) (20 * Math.log10(Math.max(0.01, volume))));
            clip.start();
        }
    }

    private static AudioInputStream ogg(Path file) throws Exception {
        byte[] raw = Files.readAllBytes(file);
        ByteBuffer data = org.lwjgl.system.MemoryUtil.memAlloc(raw.length).put(raw).flip();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var channels = stack.mallocInt(1);
            var rate = stack.mallocInt(1);
            ShortBuffer pcm = STBVorbis.stb_vorbis_decode_memory(data, channels, rate);
            if (pcm == null) throw new java.io.IOException("not an Ogg Vorbis file");
            ByteBuffer out = ByteBuffer.allocate(pcm.remaining() * 2).order(ByteOrder.LITTLE_ENDIAN);
            out.asShortBuffer().put(pcm.duplicate());
            org.lwjgl.system.libc.LibCStdlib.free(pcm);
            AudioFormat f = new AudioFormat(rate.get(0), 16, channels.get(0), true, false);
            return new AudioInputStream(new ByteArrayInputStream(out.array()), f, out.capacity() / f.getFrameSize());
        } finally {
            org.lwjgl.system.MemoryUtil.memFree(data);
        }
    }
}
