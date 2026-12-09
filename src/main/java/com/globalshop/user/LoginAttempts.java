package com.globalshop.user;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Throttles password guessing. Failed sign-ins are counted per account (email) and per client IP in a fixed
 * window; once a limit is reached, further attempts for that key are refused until the window ends, even
 * with the right password.
 *
 * - Per IP stops one source from trying many passwords or many accounts.
 * - Per account stops a distributed attack on one account (at the cost of locking it out for the window).
 *
 * Fed by the form-login success/failure handlers in SecurityConfig; enforced by LoginThrottleFilter.
 * State is in memory and per node. Behind a reverse proxy the IP comes from X-Forwarded-For
 * (server.forward-headers-strategy=framework), so the proxy must overwrite that header.
 */
@Component
public class LoginAttempts {

    private static final Logger log = LoggerFactory.getLogger(LoginAttempts.class);

    static final Duration WINDOW = Duration.ofMinutes(15);
    static final int MAX_PER_ACCOUNT = 10;
    static final int MAX_PER_IP = 20;
    /** Hard cap so a flood of distinct keys can't exhaust memory; oldest windows are dropped first. */
    private static final int MAX_KEYS = 100_000;

    private record Window(Instant start, int failures) {
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginAttempts() {
        this(Clock.systemUTC());
    }

    LoginAttempts(Clock clock) {
        this.clock = clock;
    }

    /** Whether a sign-in for this email from this IP must be refused without checking the password. */
    public boolean isBlocked(String email, String ip) {
        return failures(accountKey(email)) >= MAX_PER_ACCOUNT || failures(ipKey(ip)) >= MAX_PER_IP;
    }

    public void recordFailure(String email, String ip) {
        int account = increment(accountKey(email));
        int byIp = increment(ipKey(ip));
        if (account == MAX_PER_ACCOUNT || byIp == MAX_PER_IP) {
            log.warn("Sign-in throttled for {} minutes: account={} ({} failures), ip={} ({} failures)",
                    WINDOW.toMinutes(), normalize(email), account, ip, byIp);
        }
    }

    /** A correct password clears the account counter, not the IP counter (an attacker could log into their own account to reset it). */
    public void recordSuccess(String email) {
        windows.remove(accountKey(email));
    }

    @Scheduled(fixedDelayString = "PT5M")
    public void purgeExpired() {
        Instant now = clock.instant();
        windows.values().removeIf(w -> expired(w, now));
    }

    private int failures(String key) {
        Window w = windows.get(key);
        return w == null || expired(w, clock.instant()) ? 0 : w.failures();
    }

    private int increment(String key) {
        Instant now = clock.instant();
        if (windows.size() >= MAX_KEYS) {
            purgeExpired();
            if (windows.size() >= MAX_KEYS) {
                windows.entrySet().stream()
                        .min((a, b) -> a.getValue().start().compareTo(b.getValue().start()))
                        .ifPresent(oldest -> windows.remove(oldest.getKey()));
            }
        }
        return windows.compute(key, (k, w) -> w == null || expired(w, now) ? new Window(now, 1)
                : new Window(w.start(), w.failures() + 1)).failures();
    }

    private static boolean expired(Window w, Instant now) {
        return !now.isBefore(w.start().plus(WINDOW));
    }

    private static String accountKey(String email) {
        return "account:" + normalize(email);
    }

    private static String ipKey(String ip) {
        return "ip:" + (ip == null ? "unknown" : ip);
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
