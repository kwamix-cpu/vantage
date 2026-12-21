package vantage.account;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

/**
 * The saved accounts. The list sits with Vantage's settings, but each sign-in token in it is encrypted (AES-GCM) with
 * a key kept outside the game folder, in the player's own user folder. So a config folder or modpack that gets
 * shared doesn't hand out anyone's account. It can't stop malware already running as the player.
 */
final class AccountStore {
    /** A saved account. {@code sealed} is its encrypted refresh token, or null once Microsoft wants a new sign-in. */
    record Saved(UUID id, String name, String sealed) {}

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int IV = 12;

    private final Path file, keyFile;
    private final List<Saved> accounts = new ArrayList<>();

    AccountStore(Path file, Path keyFile) {
        this.file = file;
        this.keyFile = keyFile;
    }

    synchronized void load() throws IOException {
        accounts.clear();
        if (!Files.exists(file)) return;
        try {
            for (JsonElement e : JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonArray("accounts")) {
                JsonObject o = e.getAsJsonObject();
                accounts.add(new Saved(UUID.fromString(o.get("id").getAsString()), o.get("name").getAsString(),
                        o.has("token") ? o.get("token").getAsString() : null));
            }
        } catch (RuntimeException e) {
            // keep the unreadable file so saving again doesn't wipe it
            accounts.clear();
            Files.move(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
            throw new IOException("the saved accounts couldn't be read", e);
        }
    }

    synchronized List<Saved> list() { return List.copyOf(accounts); }

    synchronized Saved get(UUID id) {
        for (Saved s : accounts) if (s.id().equals(id)) return s;
        return null;
    }

    /** Adds the account, or updates its name and token. */
    synchronized void put(UUID id, String name, String refreshToken) throws IOException, GeneralSecurityException {
        set(new Saved(id, name, seal(id, refreshToken)));
    }

    /** Forgets the token but keeps the account listed, so the player can sign in to it again. */
    synchronized void expire(UUID id) throws IOException {
        Saved s = get(id);
        if (s != null) set(new Saved(id, s.name(), null));
    }

    synchronized void remove(UUID id) throws IOException {
        if (accounts.removeIf(s -> s.id().equals(id))) save();
    }

    private void set(Saved s) throws IOException {
        for (int i = 0; i < accounts.size(); i++) {
            if (accounts.get(i).id().equals(s.id())) {
                accounts.set(i, s);
                save();
                return;
            }
        }
        accounts.add(s);
        save();
    }

    /** The account's refresh token, or null when there is none or this computer's key can't open it. */
    synchronized String refreshToken(UUID id) {
        Saved s = get(id);
        if (s == null || s.sealed() == null) return null;
        try {
            byte[] all = Base64.getDecoder().decode(s.sealed());
            Cipher c = cipher(Cipher.DECRYPT_MODE, key(false), id, new GCMParameterSpec(128, all, 0, IV));
            return new String(c.doFinal(all, IV, all.length - IV), StandardCharsets.UTF_8);
        } catch (IOException | GeneralSecurityException | RuntimeException e) {
            return null;
        }
    }

    private String seal(UUID id, String token) throws IOException, GeneralSecurityException {
        byte[] iv = new byte[IV];
        RANDOM.nextBytes(iv);
        byte[] enc = cipher(Cipher.ENCRYPT_MODE, key(true), id, new GCMParameterSpec(128, iv)).doFinal(token.getBytes(StandardCharsets.UTF_8));
        byte[] all = new byte[IV + enc.length];
        System.arraycopy(iv, 0, all, 0, IV);
        System.arraycopy(enc, 0, all, IV, enc.length);
        return Base64.getEncoder().encodeToString(all);
    }

    private static Cipher cipher(int mode, byte[] key, UUID id, GCMParameterSpec iv) throws GeneralSecurityException {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(mode, new SecretKeySpec(key, "AES"), iv);
        c.updateAAD(id.toString().getBytes(StandardCharsets.US_ASCII)); // a token can't be moved onto another account's entry
        return c;
    }

    /** This computer's key, made the first time an account is saved. */
    private byte[] key(boolean create) throws IOException {
        if (Files.exists(keyFile)) {
            byte[] k = Files.readAllBytes(keyFile);
            if (k.length == 32) return k;
        }
        if (!create) throw new IOException("no account key on this computer");
        byte[] k = new byte[32];
        RANDOM.nextBytes(k);
        writePrivate(keyFile, k);
        return k;
    }

    private void save() throws IOException {
        JsonArray a = new JsonArray();
        for (Saved s : accounts) {
            JsonObject o = new JsonObject();
            o.addProperty("id", s.id().toString());
            o.addProperty("name", s.name());
            if (s.sealed() != null) o.addProperty("token", s.sealed());
            a.add(o);
        }
        JsonObject root = new JsonObject();
        root.add("accounts", a);
        writePrivate(file, root.toString().getBytes(StandardCharsets.UTF_8));
    }

    /** Writes a file only the player can read (where the system has such permissions), all at once. */
    private static void writePrivate(Path f, byte[] data) throws IOException {
        Files.createDirectories(f.getParent());
        Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
        Files.deleteIfExists(tmp);
        try {
            Files.createFile(tmp, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        } catch (UnsupportedOperationException e) { // Windows: the user folder is already private to the player
            Files.createFile(tmp);
        }
        Files.write(tmp, data);
        Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
    }
}
