package com.elfmcys.yesstevemodel.model;

import com.elfmcys.yesstevemodel.YesSteveModel;
import com.elfmcys.yesstevemodel.model.format.ServerAnimationInfo;
import com.elfmcys.yesstevemodel.model.format.ServerModelData;
import com.elfmcys.yesstevemodel.model.format.ServerModelInfo;
import com.elfmcys.yesstevemodel.client.gui.custom.AbstractConfig;
import com.elfmcys.yesstevemodel.client.gui.custom.configs.CheckboxConfig;
import com.elfmcys.yesstevemodel.client.gui.custom.configs.RadioConfig;
import com.elfmcys.yesstevemodel.client.gui.custom.configs.RangeConfig;
import com.elfmcys.yesstevemodel.util.data.OrderedStringMap;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonSerializer;
import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;

final class ServerModelFileIndex {
    private static final TypeToken<OrderedStringMap<String, String>> ORDERED_STRINGS = new TypeToken<>() {};
    private static final Gson GSON = new GsonBuilder()
            .serializeNulls()
            .serializeSpecialFloatingPointValues()
            .registerTypeAdapter(ORDERED_STRINGS.getType(),
                    (JsonSerializer<OrderedStringMap<String, String>>) (map, type, context) -> {
                        JsonObject object = new JsonObject();
                        for (String key : map.getKeys()) object.addProperty(key, map.get(key));
                        return object;
                    })
            .registerTypeAdapter(ORDERED_STRINGS.getType(),
                    (JsonDeserializer<OrderedStringMap<String, String>>) (json, type, context) -> {
                        var entries = new Object2ObjectArrayMap<String, String>();
                        json.getAsJsonObject().entrySet().forEach(entry ->
                                entries.put(entry.getKey(), context.deserialize(entry.getValue(), String.class)));
                        return new OrderedStringMap<>(entries);
                    })
            .registerTypeAdapter(AbstractConfig.class,
                    (JsonDeserializer<AbstractConfig>) (json, type, context) -> switch (json.getAsJsonObject().get("type").getAsString()) {
                        case CheckboxConfig.TYPE -> context.deserialize(json, CheckboxConfig.class);
                        case RadioConfig.TYPE -> context.deserialize(json, RadioConfig.class);
                        case RangeConfig.TYPE -> context.deserialize(json, RangeConfig.class);
                        default -> throw new JsonParseException("Unknown animation configuration type");
                    })
            .create();
    private static final TypeToken<Map<String, Entry>> TYPE = new TypeToken<>() {};
    // Bump when the parser or server cache format changes incompatibly.
    private static final Path PATH = ServerModelManager.CACHE.resolve("source-models-v1.json");

    private final Map<String, Entry> previous;
    private final Map<String, Entry> current = new HashMap<>();
    private int hits;

    ServerModelFileIndex() {
        Map<String, Entry> entries = null;
        if (Files.isRegularFile(PATH)) {
            try (var reader = Files.newBufferedReader(PATH)) {
                entries = GSON.fromJson(reader, TYPE);
            } catch (IOException | RuntimeException e) {
                YesSteveModel.LOGGER.warn("[YSM] Could not read source model index", e);
            }
        }
        previous = entries == null ? Map.of() : entries;
    }

    Entry find(String source, String fingerprint) {
        Entry entry = previous.get(source);
        return entry != null && fingerprint.equals(entry.fingerprint()) ? entry : null;
    }

    void retain(String source, Entry entry, boolean hit) {
        current.put(source, entry);
        if (hit) hits++;
    }

    void save() {
        YesSteveModel.LOGGER.info("[YSM] Reused {} of {} indexed source models", hits, current.size());
        if (hits == current.size() && current.keySet().equals(previous.keySet())) return;
        Path temp = PATH.resolveSibling(PATH.getFileName() + ".tmp");
        try {
            try (var writer = Files.newBufferedWriter(temp)) {
                GSON.toJson(current, TYPE.getType(), writer);
            }
            Files.move(temp, PATH, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException e) {
            YesSteveModel.LOGGER.warn("[YSM] Could not save source model index", e);
        }
    }

    record Entry(String fingerprint, String modelHash, ServerModelInfo info,
                 Map<String, String[]> animations, String[] textures, String[][] projectiles, String[][] vehicles) {
        ServerModelData toModel(String modelId, boolean isAuth, boolean customSkin) {
            if (info == null || !modelHash.equals(info.getModelHash())) {
                throw new IllegalArgumentException("Invalid model information in source index");
            }
            return new ServerModelData(modelId, new ServerAnimationInfo(animations, textures),
                    projectiles, vehicles, info, customSkin, isAuth);
        }
    }
}
