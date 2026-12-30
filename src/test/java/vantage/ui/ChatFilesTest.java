package vantage.ui;

import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** Emojis in messages, and what is sent along with them. */
class ChatFilesTest {
    @Test void emojisAreFoundBetweenWords() {
        assertEquals(1, Emoji.split("hello there").size());
        assertEquals(3, Emoji.split("ok :star: thanks").size());
        assertEquals(1, Emoji.split("at 10:30:15 :nothing:").stream().map(Object::toString).distinct().count());
    }

    @Test void onlyEmojisAreDrawnBig() {
        assertNotNull(Emoji.only(":star: :star:"));
        assertEquals(2, Emoji.only(":star: :star:").size());
        assertNull(Emoji.only("nice :star:"));
    }

    @Test void picturesAreMadeSmallEnough() throws Exception {
        BufferedImage img = new BufferedImage(2560, 1440, BufferedImage.TYPE_INT_RGB);
        Random r = new Random(1);
        for (int y = 0; y < 1440; y++) for (int x = 0; x < 2560; x++) img.setRGB(x, y, r.nextInt() & 0xFFFFFF);   // the worst there is
        byte[] out = null;
        for (Object o : ChatFiles.shrink(img)) if (o instanceof byte[] b) out = b;
        assertNotNull(out);
        assertTrue(out.length <= 210_000, "" + out.length);
        BufferedImage back = ChatFiles.read(out);
        assertTrue(back.getWidth() <= 960 && Math.abs(back.getWidth() / (double) back.getHeight() - 16 / 9.0) < 0.02);
    }

    @Test void aProfileComesBackAsItWas() throws Exception {
        String s = "hud.fps.enabled=true\n".repeat(400);
        assertTrue(ChatFiles.pack(s).length() < 1000);
        assertEquals(s, ChatFiles.unpack(ChatFiles.pack(s), 100_000));
        assertThrows(java.io.IOException.class, () -> ChatFiles.unpack(ChatFiles.pack(s), 1000));   // something small that turns out huge
    }
}
