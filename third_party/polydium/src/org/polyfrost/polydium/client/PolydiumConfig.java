package org.polyfrost.polydium.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import org.polyfrost.polydium.compat.CwbBorderlessPresent;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;

/** Keeps Polydium's settings in config/polydium-vantage.json, in place of its OneConfig page. */
public final class PolydiumConfig {
    public static final PolydiumConfig INSTANCE = new PolydiumConfig();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private PolydiumConfig() {
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("polydium-vantage.json");
    }

    public void preload() {
        if (!Files.exists(file())) return;
        try {
            JsonObject saved = GSON.fromJson(Files.readString(file()), JsonObject.class);
            if (saved == null) return;
            for (Field f : PolydiumToggles.class.getFields()) {
                JsonElement v = saved.get(f.getName());
                if (v == null || !Modifier.isStatic(f.getModifiers())) continue;
                if (f.getType() == boolean.class) f.setBoolean(null, v.getAsBoolean());
                else if (f.getType() == int.class) f.setInt(null, v.getAsInt());
            }
        } catch (Exception e) {
            LoggerFactory.getLogger("Polydium").warn("Couldn't read {}, so the default settings are used", file(), e);
        }
    }

    public void save() {
        try {
            JsonObject out = new JsonObject();
            for (Field f : PolydiumToggles.class.getFields()) {
                if (!Modifier.isStatic(f.getModifiers())) continue;
                if (f.getType() == boolean.class) out.addProperty(f.getName(), f.getBoolean(null));
                else if (f.getType() == int.class) out.addProperty(f.getName(), f.getInt(null));
            }
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(out));
        } catch (Exception e) {
            LoggerFactory.getLogger("Polydium").warn("Couldn't save {}", file(), e);
        }
        CwbBorderlessPresent.invalidateSurface();
    }
}
