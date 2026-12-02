package com.elfmcys.yesstevemodel.util;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Lightweight executable contract test (run with the project's test task). */
public final class ModelLoadOrderTest {
    @Test
    public void preservesFullCatalogAndPrioritizesStableIds() {
        Map<String, String> catalog = new LinkedHashMap<>();
        catalog.put("default", "same-hash-a");
        catalog.put("alias", "same-hash-b");
        catalog.put("other", "different-hash");

        List<String> ordered = ModelLoadOrder.prioritize(catalog, List.of("other", "other", "missing"), "default");
        check(ordered.equals(List.of("different-hash", "same-hash-a", "same-hash-b")), "stable full ordering");
        check(ModelLoadOrder.prioritize(catalog, null, "missing").equals(List.of("same-hash-a", "same-hash-b", "different-hash")), "fallback and null priority");
        check(ordered.size() == catalog.size(), "complete catalog retained");
    }

    @Test
    public void skipsMissingAndDuplicateIdsAndUsesFallback() {
        Map<String, String> catalog = new LinkedHashMap<>();
        catalog.put("default", "same-hash-a");
        catalog.put("alias", "same-hash-b");
        catalog.put("other", "different-hash");
        check(ModelLoadOrder.prioritize(catalog, List.of("other", "other", "missing"), "default")
                .equals(List.of("different-hash", "same-hash-a", "same-hash-b")), "priority and stable remainder");
        check(ModelLoadOrder.prioritize(catalog, null, "missing")
                .equals(List.of("same-hash-a", "same-hash-b", "different-hash")), "fallback and null priority");
    }

    @Test
    public void prioritizesUniqueTransfersWithoutChangingAliasOrder() {
        record Requested(String name, String hash) {}
        List<Requested> requested = List.of(
                new Requested("default", "a"),
                new Requested("alias-default", "a"),
                new Requested("other", "b"),
                new Requested("alias-other", "b"),
                new Requested("unlisted", "c"));
        List<Requested> ordered = ModelLoadOrder.prioritizeKeys(requested, List.of("b", "a"), Requested::hash);
        check(ordered.equals(List.of(requested.get(2), requested.get(3), requested.get(0), requested.get(1), requested.get(4))),
                "priority by unique hash while preserving same-hash alias order and leftovers");
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
}
