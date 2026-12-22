package vantix.speed;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.nio.ByteOrder;
import java.security.GeneralSecurityException;
import java.security.Key;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import javax.crypto.Cipher;
import javax.crypto.ShortBufferException;

/**
 * Reads what an online server sends: AES in CFB8, as the game does it. In that mode each byte takes a whole AES block
 * made of the 16 encrypted bytes before it. When reading, those are all there already, so many blocks can go through AES
 * in one go, and not one by one.
 */
public final class Decrypt {
    private static final VarHandle LONG = MethodHandles.byteArrayViewVarHandle(long[].class, ByteOrder.LITTLE_ENDIAN);
    private static final int MANY = 512;
    /** The keys of the ciphers the game made for reading, until its connection asks. */
    private static final Map<Cipher, byte[]> KEYS = Collections.synchronizedMap(new WeakHashMap<>());

    private final Cipher aes;
    private final byte[] blocks = new byte[MANY * 16], mixed = new byte[MANY * 16];
    /** The last 16 encrypted bytes, and then the new ones. */
    private byte[] in = new byte[4096];

    private Decrypt(Key key, byte[] start) throws GeneralSecurityException {
        aes = Cipher.getInstance("AES/ECB/NoPadding");
        aes.init(Cipher.ENCRYPT_MODE, key);
        System.arraycopy(start, 0, in, 0, 16);
    }

    public static void made(int mode, Key key, Cipher game) {
        byte[] k = key.getEncoded();
        if (mode == Cipher.DECRYPT_MODE && k != null && k.length == 16 && "AES/CFB8/NoPadding".equals(game.getAlgorithm())) KEYS.put(game, k);
    }

    /** Does the same as that cipher, or null if it isn't one of the game's for reading. */
    public static Decrypt like(Cipher game) {
        byte[] k = KEYS.remove(game);
        if (k == null) return null;
        try {
            // the game starts with the key itself
            return new Decrypt(new javax.crypto.spec.SecretKeySpec(k, "AES"), k);
        } catch (GeneralSecurityException e) {
            return null;
        }
    }

    /** Where to put the next {@code n} bytes, at 16. */
    public byte[] room(int n) {
        if (in.length < n + 16) {
            byte[] more = new byte[Math.max(n + 16, in.length * 2)];
            System.arraycopy(in, 0, more, 0, 16);
            in = more;
        }
        return in;
    }

    public void read(int n, byte[] out, int to) throws ShortBufferException {
        byte[] in = this.in, b = blocks, m = mixed;
        for (int at = 0; at < n; at += MANY) {
            int k = Math.min(MANY, n - at);
            for (int i = 0; i < k; i++) {
                LONG.set(b, i << 4, (long) LONG.get(in, at + i));
                LONG.set(b, (i << 4) + 8, (long) LONG.get(in, at + i + 8));
            }
            aes.update(b, 0, k << 4, m, 0);
            for (int i = 0; i < k; i++) out[to + at + i] = (byte) (in[16 + at + i] ^ m[i << 4]);
        }
        System.arraycopy(in, n, in, 0, 16);
    }
}
