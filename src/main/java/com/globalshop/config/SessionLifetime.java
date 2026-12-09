package com.globalshop.config;

import java.time.Duration;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Sessions start short-lived (server.servlet.session.timeout): any page with a POST form creates one for its
 * CSRF token, so crawlers and one-page visitors would otherwise leave a row in spring_session for a week.
 * Once a visitor puts something in the cart or signs in, the session is kept for {@link #KEEP}.
 */
public final class SessionLifetime {

    public static final Duration KEEP = Duration.ofDays(7);

    private SessionLifetime() {
    }

    public static void keep(HttpServletRequest request) {
        request.getSession().setMaxInactiveInterval((int) KEEP.toSeconds());
    }
}
