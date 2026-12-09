package com.globalshop;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.globalshop.user.RegisterForm;
import com.globalshop.user.UserService;

/** Sign-in throttling through the real form-login chain (events, filter, redirects). */
class LoginThrottleTest extends PostgresIntegrationTest {

    private static final String PASSWORD = "right-password-1";

    @Autowired MockMvc mvc;
    @Autowired UserService users;

    @Test
    void accountIsLockedAfterTenFailuresEvenWithTheRightPassword() throws Exception {
        String email = newUser("locked");
        for (int i = 0; i < 10; i++) {
            // Different IPs: a distributed attack on one account.
            login(email, "wrong-" + i, ip("10.1.0." + i)).andExpect(redirectedUrl("/login?error"));
        }
        login(email, PASSWORD, ip("10.1.0.99")).andExpect(redirectedUrl("/login?locked"));
    }

    @Test
    void successResetsTheAccountCounter() throws Exception {
        String email = newUser("reset");
        for (int i = 0; i < 9; i++) {
            login(email, "wrong", ip("10.2.0." + i)).andExpect(redirectedUrl("/login?error"));
        }
        login(email, PASSWORD, ip("10.2.0.50")).andExpect(redirectedUrl("/"));
        login(email, "wrong", ip("10.2.0.51")).andExpect(redirectedUrl("/login?error"));
        login(email, PASSWORD, ip("10.2.0.52")).andExpect(redirectedUrl("/"));
    }

    @Test
    void ipIsBlockedAfterTwentyFailuresAcrossAccounts() throws Exception {
        String victim = newUser("ip-victim");
        RequestPostProcessor attacker = ip("10.3.0.1");
        for (int i = 0; i < 20; i++) {
            login("nobody-" + i + "@example.com", "guess", attacker).andExpect(redirectedUrl("/login?error"));
        }
        login(victim, PASSWORD, attacker).andExpect(redirectedUrl("/login?locked"));
        // The same account from another address is unaffected.
        login(victim, PASSWORD, ip("10.3.0.2")).andExpect(redirectedUrl("/"));
    }

    private org.springframework.test.web.servlet.ResultActions login(String email, String password, RequestPostProcessor ip)
            throws Exception {
        return mvc.perform(post("/login").with(csrf()).with(ip).param("username", email).param("password", password));
    }

    private static RequestPostProcessor ip(String address) {
        return request -> {
            request.setRemoteAddr(address);
            return request;
        };
    }

    private String newUser(String prefix) {
        RegisterForm f = new RegisterForm();
        f.setEmail(prefix + "-" + System.nanoTime() + "@example.com");
        f.setPassword(PASSWORD);
        users.register(f);
        return f.getEmail();
    }
}
