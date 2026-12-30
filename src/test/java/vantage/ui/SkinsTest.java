package vantage.ui;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/** What is sent to Minecraft's skin service, and how skin pictures are read. */
class SkinsTest {
    @Test void sendsTheSkinAndSaysWhatWentWrong() throws Exception {
        int[] answer = {200};
        String[] got = new String[3];
        HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        s.createContext("/", x -> {
            got[0] = x.getRequestHeaders().getFirst("Authorization");
            got[1] = x.getRequestHeaders().getFirst("Content-Type");
            got[2] = new String(x.getRequestBody().readAllBytes(), StandardCharsets.ISO_8859_1);
            x.sendResponseHeaders(answer[0], -1);
            x.close();
        });
        s.start();
        try {
            URI to = URI.create("http://127.0.0.1:" + s.getAddress().getPort() + "/skins");
            byte[] png = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 0, (byte) 255};
            assertNull(Skins.send(to, "abc", true, png));
            assertEquals("Bearer abc", got[0]);
            String edge = got[1].substring(got[1].indexOf("boundary=") + 9);
            assertEquals("--" + edge + "\r\nContent-Disposition: form-data; name=\"variant\"\r\n\r\nslim\r\n--" + edge
                    + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\nContent-Type: image/png\r\n\r\n"
                    + new String(png, StandardCharsets.ISO_8859_1) + "\r\n--" + edge + "--\r\n", got[2]);
            assertNull(Skins.send(to, "abc", false, png));
            assertTrue(got[2].contains("\r\n\r\nclassic\r\n"));
            answer[0] = 401;
            assertTrue(Skins.send(to, "abc", false, png).contains("not signed in"));
            answer[0] = 429;
            assertTrue(Skins.send(to, "abc", false, png).contains("too many"));
        } finally { s.stop(0); }
        assertTrue(Skins.send(URI.create("http://127.0.0.1:1/"), "abc", false, new byte[1]).contains("can't be reached"));
    }

    @Test void slimArmsLeaveTheirFourthColumnEmpty() {
        BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        assertTrue(Skins.slim(img));
        img.setRGB(54, 25, 0xFF112233);
        assertFalse(Skins.slim(img));
    }

    @Test void oldSkinsGetTheirLeftArmAndLeg() {
        BufferedImage img = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
        img.setRGB(44, 20, 0xFF112233);   // the front of the right arm, its outer edge
        BufferedImage all = Skins.whole(img);
        assertEquals(64, all.getHeight());
        assertEquals(0xFF112233, all.getRGB(44, 20));
        assertEquals(0xFF112233, all.getRGB(39, 52));   // the left arm's front, mirrored
    }
}
