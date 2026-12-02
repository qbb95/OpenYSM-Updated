package com.elfmcys.yesstevemodel.util;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Builds a stable full catalog with requested models moved to its front. */
public final class ModelLoadOrder {
    private ModelLoadOrder() {
    }

    public static <T> List<T> prioritize(Map<String, T> catalog, Collection<String> priorityIds, String fallbackId) {
        LinkedHashMap<String, T> ordered = new LinkedHashMap<>();
        if (priorityIds != null) {
            for (String id : priorityIds) {
                if (id == null || id.isEmpty()) continue;
                T value = catalog.get(id);
                if (value != null) ordered.putIfAbsent(id, value);
            }
        }
        if (fallbackId != null && !fallbackId.isEmpty()) {
            T fallback = catalog.get(fallbackId);
            if (fallback != null) ordered.putIfAbsent(fallbackId, fallback);
        }
        for (Map.Entry<String, T> entry : catalog.entrySet()) {
            ordered.putIfAbsent(entry.getKey(), entry.getValue());
        }
        return new ArrayList<>(ordered.values());
    }

    public static <T, K> List<T> prioritizeKeys(Collection<T> requested, Collection<K> priorityKeys, Function<T, K> keyOf) {
        List<T> remaining = new ArrayList<>(requested);
        List<T> ordered = new ArrayList<>(requested.size());
        if (priorityKeys == null || priorityKeys.isEmpty()) return remaining;
        for (K key : priorityKeys) {
            if (key == null) continue;
            for (int i = 0; i < remaining.size();) {
                T value = remaining.get(i);
                if (key.equals(keyOf.apply(value))) {
                    ordered.add(value);
                    remaining.remove(i);
                } else {
                    i++;
                }
            }
        }
        ordered.addAll(remaining);
        return ordered;
    }
}
