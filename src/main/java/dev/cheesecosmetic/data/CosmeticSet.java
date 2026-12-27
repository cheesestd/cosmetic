package dev.cheesecosmetic.data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CosmeticSet {
    public static final int MAX_ITEMS = 64;
    public static final CosmeticSet EMPTY = new CosmeticSet(List.of(), 0L);

    public final List<WornItem> items;

    public final long receivedAt;

    public CosmeticSet(List<WornItem> items, long receivedAt) {
        this.items = List.copyOf(items);
        this.receivedAt = receivedAt;
    }

    public static CosmeticSet of(List<WornItem> raw, long receivedAt) {
        Map<String, WornItem> bySlot = new LinkedHashMap<>();
        for (WornItem item : raw) {
            if (item == null || !item.valid()) continue;
            bySlot.put(item.slot, item);
        }
        List<WornItem> out = new ArrayList<>(bySlot.values());
        if (out.size() > MAX_ITEMS) {
            out = new ArrayList<>(out.subList(out.size() - MAX_ITEMS, out.size()));
        }
        return new CosmeticSet(out, receivedAt);
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    public static final class WornItem {
        public final String id;
        public final String slot;
        public final String variant;

        public WornItem(String id, String slot, String variant) {
            this.id = id;
            this.slot = slot;
            this.variant = variant;
        }

        public boolean valid() {
            return id != null && !id.isBlank() && slot != null && !slot.isBlank();
        }
    }
}
