package com.globalshop.user;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class LoginAttemptsTest {

    /** A clock the test can move forward. */
    static final class MovableClock extends Clock {
        Instant now = Instant.parse("2026-12-09T00:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private final MovableClock clock = new MovableClock();
    private final LoginAttempts attempts = new LoginAttempts(clock);

    @Test
    void blocksAccountAtLimitRegardlessOfCaseAndUnblocksAfterWindow() {
        for (int i = 0; i < LoginAttempts.MAX_PER_ACCOUNT; i++) {
            assertThat(attempts.isBlocked("User@Example.com", "1.1.1." + i)).isFalse();
            attempts.recordFailure(i % 2 == 0 ? "user@example.com" : " USER@example.com ", "1.1.1." + i);
        }
        assertThat(attempts.isBlocked("user@example.com", "9.9.9.9")).isTrue();
        assertThat(attempts.isBlocked("other@example.com", "9.9.9.9")).isFalse();

        clock.now = clock.now.plus(LoginAttempts.WINDOW);
        assertThat(attempts.isBlocked("user@example.com", "9.9.9.9")).isFalse();
    }

    @Test
    void successClearsAccountButNotIp() {
        for (int i = 0; i < LoginAttempts.MAX_PER_IP - 1; i++) {
            attempts.recordFailure("a" + i + "@example.com", "2.2.2.2");
        }
        attempts.recordFailure("me@example.com", "2.2.2.2");
        attempts.recordSuccess("me@example.com");
        assertThat(attempts.isBlocked("anyone@example.com", "2.2.2.2")).isTrue();
    }

    @Test
    void purgeDropsExpiredWindows() {
        attempts.recordFailure("x@example.com", "3.3.3.3");
        clock.now = clock.now.plus(LoginAttempts.WINDOW).plus(Duration.ofSeconds(1));
        attempts.purgeExpired();
        attempts.recordFailure("x@example.com", "3.3.3.3");
        assertThat(attempts.isBlocked("x@example.com", "3.3.3.3")).isFalse();
    }
}
