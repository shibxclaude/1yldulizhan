package com.globalshop.web.store;

import java.time.Duration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.globalshop.config.ShopProperties;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Privacy and returns policies, and dismissing the cookie notice. */
@Controller
public class PolicyController {

    /** Remembers that the visitor dismissed the cookie notice. app.js sets the same cookie without a page load. */
    static final String NOTICE_COOKIE = "cookie_notice";
    static final Duration NOTICE_COOKIE_AGE = Duration.ofDays(365);

    private final ShopProperties props;

    public PolicyController(ShopProperties props) {
        this.props = props;
    }

    @GetMapping("/privacy")
    public String privacy() {
        return "store/privacy";
    }

    @GetMapping("/returns")
    public String returns() {
        return "store/returns";
    }

    /**
     * The notice's no-JavaScript path: a plain GET form, so it needs no CSRF token and creates no session.
     * Only a local path is accepted as {@code next}, so this cannot be used as an open redirect.
     */
    @GetMapping("/cookie-notice")
    public String dismissNotice(@RequestParam(required = false) String next, HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(NOTICE_COOKIE, "dismissed")
                .path("/")
                .maxAge(NOTICE_COOKIE_AGE)
                .sameSite("Lax")
                .secure(props.publicUrl().startsWith("https://"))
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        return "redirect:" + localPath(next);
    }

    static boolean noticeDismissed(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie c : cookies) {
                if (NOTICE_COOKIE.equals(c.getName())) {
                    return true;
                }
            }
        }
        return false;
    }

    /** {@code next} if it is a path on this site, otherwise the home page. */
    static String localPath(String next) {
        if (next == null || next.length() > 2000 || !next.startsWith("/") || next.startsWith("//")
                || next.startsWith("/\\") || next.chars().anyMatch(ch -> ch < 0x20 || ch == 0x7f)) {
            return "/";
        }
        return next;
    }
}
