package com.globalshop.web.store;

import java.io.Serial;
import java.io.Serializable;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Iterator;
import java.util.LinkedHashSet;

import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.SessionScope;

/**
 * Remembers which checkout-page tokens this session was given, so a submit carrying a token that was never
 * issued here (a page from before a deploy, a forged form) is sent back to review the checkout.
 *
 * It does not prevent duplicate orders by itself: sessions live in the database and concurrent requests each
 * work on their own copy, so in-memory locks can't serialize them. Duplicates are stopped by the unique
 * orders.checkout_token index instead (see CheckoutController).
 */
@Component
@SessionScope
public class CheckoutTokens implements Serializable {

    @Serial
    private static final long serialVersionUID = 2L;
    private static final SecureRandom RANDOM = new SecureRandom();
    /** A few open tabs' worth; the oldest token is forgotten first. */
    private static final int MAX_ISSUED = 10;

    private final LinkedHashSet<String> issued = new LinkedHashSet<>();

    /** Issues a token for a newly rendered checkout page. */
    public synchronized String issue() {
        byte[] bytes = new byte[18];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        issued.add(token);
        Iterator<String> oldestFirst = issued.iterator();
        for (int excess = issued.size() - MAX_ISSUED; excess > 0; excess--) {
            oldestFirst.next();
            oldestFirst.remove();
        }
        return token;
    }

    public synchronized boolean wasIssued(String token) {
        return token != null && issued.contains(token);
    }
}
