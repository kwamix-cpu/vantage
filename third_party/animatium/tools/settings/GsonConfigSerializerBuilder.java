/*
 * Part of the build of Animatium that Vantage ships. It stands in for the settings library Animatium normally needs.
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
 * License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any
 * later version. It comes without any warranty. See the LICENSE file for the full terms.
 */
package org.visuals.legacy.animatium.settings;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.awt.Color;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;

/** Reads and writes the same file as the normal Animatium, so settings carry over both ways. */
public final class GsonConfigSerializerBuilder<T> {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder()
            .setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
            .serializeNulls()
            .registerTypeHierarchyAdapter(Color.class, (JsonSerializer<Color>) (color, type, context) -> new JsonPrimitive(color.getRGB()))
            .registerTypeHierarchyAdapter(Color.class, (JsonDeserializer<Color>) (json, type, context) -> new Color(json.getAsInt(), true))
            .setPrettyPrinting()
            .create();

    private Path path;

    public static <T> GsonConfigSerializerBuilder<T> create(ConfigClassHandler<T> config) {
        return new GsonConfigSerializerBuilder<>();
    }

    public GsonConfigSerializerBuilder<T> setPath(Path path) {
        this.path = path;
        return this;
    }

    public GsonConfigSerializerBuilder<T> build() {
        return this;
    }

    void save(T config) {
        final JsonObject json = new JsonObject();
        try {
            for (final Field field : config.getClass().getFields()) {
                if (field.isAnnotationPresent(SerialEntry.class)) {
                    json.add(field.getName(), GSON.toJsonTree(field.get(config), field.getType()));
                }
            }
            Files.createDirectories(this.path.getParent());
            Files.writeString(this.path, GSON.toJson(json));
        } catch (final IOException | ReflectiveOperationException exception) {
            LOGGER.error("Could not save {}", this.path, exception);
        }
    }

    void load(T config) {
        if (!Files.exists(this.path)) {
            this.save(config);
            return;
        }
        final JsonObject json;
        try {
            json = JsonParser.parseString(Files.readString(this.path)).getAsJsonObject();
        } catch (final IOException | RuntimeException exception) {
            LOGGER.error("Could not read {}, using the defaults", this.path, exception);
            return;
        }
        for (final Field field : config.getClass().getFields()) {
            final JsonElement element = json.get(field.getName());
            if (!field.isAnnotationPresent(SerialEntry.class) || element == null || element.isJsonNull()) continue;
            try {
                field.set(config, GSON.fromJson(element, field.getType()));
            } catch (final RuntimeException | ReflectiveOperationException exception) {
                LOGGER.error("Could not read '{}' from {}, using its defaults", field.getName(), this.path, exception);
            }
        }
    }
}
