package com.globalshop.web.store;

import java.io.Serial;
import java.io.Serializable;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.SessionScope;

/**
 * One-time tokens for the checkout form, so a double click, a second tab or the back button can't place
 * the same cart twice. Each rendered checkout page carries a token; the first submit with it places the
 * order and remembers it, any later submit with the same token is sent to that order instead.
 */
@Component
@SessionScope
public class CheckoutTokens implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int MAX_OPEN = 10;
    private static final int MAX_PLACED = 10;

    public record PlacedOrder(String orderNo, String accessToken) implements Serializable {
    }

    /** Serializes order placement within one session; ReentrantLock is serializable, unlike a plain monitor. */
    private final ReentrantLock lock = new ReentrantLock();
    private final LinkedHashSet<String> open = new LinkedHashSet<>();
    private final LinkedHashMap<String, PlacedOrder> placed = new LinkedHashMap<>();

    /** Issues a token for a newly rendered checkout page. */
    public String issue() {
        byte[] bytes = new byte[18];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        lock.lock();
        try {
            open.add(token);
            trim(open.iterator(), open.size() - MAX_OPEN);
            return token;
        } finally {
            lock.unlock();
        }
    }

    /**
     * Holds the session's checkout lock while placing an order. Called through the session-scoped proxy, so
     * the lock belongs to this shopper's session only. Returns false if it couldn't be acquired in time.
     */
    public boolean lock() {
        try {
            return lock.tryLock(15, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    public void unlock() {
        lock.unlock();
    }

    /** The order already placed with this token, if any. Call while holding {@link #lock()}. */
    public PlacedOrder placedWith(String token) {
        return token == null ? null : placed.get(token);
    }

    /** Whether the token was issued and not used yet. Call while holding {@link #lock()}. */
    public boolean isOpen(String token) {
        return token != null && open.contains(token);
    }

    /** Marks the token as used by this order. Call while holding {@link #lock()}. */
    public void markPlaced(String token, String orderNo, String accessToken) {
        open.remove(token);
        placed.put(token, new PlacedOrder(orderNo, accessToken));
        trim(placed.keySet().iterator(), placed.size() - MAX_PLACED);
    }

    private static void trim(Iterator<String> oldestFirst, int excess) {
        for (int i = 0; i < excess && oldestFirst.hasNext(); i++) {
            oldestFirst.next();
            oldestFirst.remove();
        }
    }
}
