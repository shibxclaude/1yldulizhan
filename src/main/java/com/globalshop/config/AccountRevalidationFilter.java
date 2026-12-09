package com.globalshop.config;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;

import com.globalshop.user.ShopUserPrincipal;
import com.globalshop.user.UserRepository;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * The principal stored in the session is a snapshot taken at login. On every request, re-check the
 * account in the database and log the session out if it was deleted, disabled or its role changed,
 * so disabling a user or revoking admin rights takes effect immediately instead of when the session expires.
 *
 * Not a Spring bean on purpose: Boot would also register it as a plain servlet filter.
 */
class AccountRevalidationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(AccountRevalidationFilter.class);

    private final UserRepository users;
    private final SecurityContextLogoutHandler logout = new SecurityContextLogoutHandler();

    AccountRevalidationFilter(UserRepository users) {
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof ShopUserPrincipal principal) {
            boolean stillValid = users.findById(principal.getId())
                    .filter(u -> u.isEnabled() && u.getRole() == principal.getRole())
                    .isPresent();
            if (!stillValid) {
                log.info("Session of user {} ended: account disabled, removed or role changed", principal.getId());
                // Clears the security context and invalidates the session; the request continues as anonymous.
                logout.logout(request, response, auth);
            }
        }
        chain.doFilter(request, response);
    }
}
