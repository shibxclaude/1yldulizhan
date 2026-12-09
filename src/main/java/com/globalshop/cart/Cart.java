package com.globalshop.cart;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.SessionScope;

/**
 * Session cart: only variant ids and quantities are kept; prices and stock are always
 * re-read from the database so the shopper never pays a stale price.
 */
@Component
@SessionScope
public class Cart implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final int MAX_QTY_PER_LINE = 99;
    public static final int MAX_LINES = 50;

    private final LinkedHashMap<Long, Integer> items = new LinkedHashMap<>();

    public synchronized void add(Long variantId, int quantity) {
        if (quantity <= 0) {
            return;
        }
        if (!items.containsKey(variantId) && items.size() >= MAX_LINES) {
            return;
        }
        items.merge(variantId, quantity, (a, b) -> Math.min(a + b, MAX_QTY_PER_LINE));
    }

    public synchronized void update(Long variantId, int quantity) {
        if (quantity <= 0) {
            items.remove(variantId);
        } else if (items.containsKey(variantId)) {
            items.put(variantId, Math.min(quantity, MAX_QTY_PER_LINE));
        }
    }

    public synchronized void remove(Long variantId) {
        items.remove(variantId);
    }

    public synchronized void clear() {
        items.clear();
    }

    public synchronized Map<Long, Integer> getItems() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(items));
    }

    public synchronized int getTotalQuantity() {
        return items.values().stream().mapToInt(Integer::intValue).sum();
    }

    public synchronized boolean isEmpty() {
        return items.isEmpty();
    }
}
