package dev.cheesecosmetic.data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

public final class CosmeticCatalog {
    private final List<CatalogItem> items;
    private final java.util.Map<String, CatalogItem> byExact;
    private final java.util.Map<String, CatalogItem> byLower;

    public CosmeticCatalog(List<CatalogItem> items) {
        this.items = List.copyOf(items);
        this.byExact = new HashMap<>();
        this.byLower = new HashMap<>();
        for (CatalogItem item : items) {
            byExact.putIfAbsent(item.id, item);
            byLower.putIfAbsent(item.id.toLowerCase(Locale.ROOT), item);
            if (item.baseId != null && !item.baseId.isEmpty()) {

                byExact.putIfAbsent(item.baseId, item);
            }
        }
    }

    public List<CatalogItem> items() {
        return items;
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    public CatalogItem find(String id) {
        if (id == null) return null;
        CatalogItem item = byExact.get(id);
        if (item != null) return item;
        return byLower.get(id.toLowerCase(Locale.ROOT));
    }

    public static CosmeticCatalog empty() {
        return new CosmeticCatalog(new ArrayList<>());
    }
}
