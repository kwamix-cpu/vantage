package vantage.account;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AccountStoreTest {
    private static final UUID A = new UUID(1, 2), B = new UUID(3, 4);

    @TempDir Path dir;

    private AccountStore open(String key) throws IOException {
        AccountStore s = new AccountStore(dir.resolve("game/accounts.json"), dir.resolve(key));
        s.load();
        return s;
    }

    @Test
    void savesEncryptedAndReadsBack() throws Exception {
        AccountStore s = open("key");
        s.put(A, "One", "token-one");
        s.put(B, "Two", "token-two");
        s.put(A, "Renamed", "token-new");
        assertFalse(Files.readString(dir.resolve("game/accounts.json")).contains("token-"));

        AccountStore again = open("key");
        assertEquals(2, again.list().size());
        assertEquals("Renamed", again.get(A).name());
        assertEquals("token-new", again.refreshToken(A));
        again.expire(A);
        assertNull(again.refreshToken(A));
        again.remove(B);
        assertEquals(1, open("key").list().size());
    }

    @Test
    void uselessWithoutThisComputersKey() throws Exception {
        open("key").put(A, "One", "token-one");
        assertNull(open("other").refreshToken(A));
        // nor can a token be moved onto another account
        Path f = dir.resolve("game/accounts.json");
        Files.writeString(f, Files.readString(f).replace(A.toString(), B.toString()));
        assertNull(open("key").refreshToken(B));
    }

    @Test
    void aBrokenFileIsKept() throws Exception {
        Files.createDirectories(dir.resolve("game"));
        Files.writeString(dir.resolve("game/accounts.json"), "{oops");
        assertThrows(IOException.class, () -> open("key"));
        assertTrue(Files.exists(dir.resolve("game/accounts.json.broken")));
    }
}
