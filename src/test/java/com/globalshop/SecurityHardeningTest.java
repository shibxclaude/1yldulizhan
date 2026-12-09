package com.globalshop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.globalshop.user.UserRepository;

import jakarta.servlet.http.Cookie;

class SecurityHardeningTest extends PostgresIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;

    @Test
    void registeringAnExistingEmailLooksExactlyLikeANewRegistration() throws Exception {
        String email = "enum-" + System.nanoTime() + "@example.com";
        MvcResult first = register(email);
        MvcResult second = register(email.toUpperCase());

        assertThat(second.getResponse().getStatus()).isEqualTo(first.getResponse().getStatus()).isEqualTo(302);
        assertThat(second.getResponse().getRedirectedUrl()).isEqualTo(first.getResponse().getRedirectedUrl());
        assertThat(second.getFlashMap().get("message")).isEqualTo(first.getFlashMap().get("message")).isNotNull();
        assertThat(second.getFlashMap().keySet()).isEqualTo(first.getFlashMap().keySet());
        assertThat(users.findByEmailIgnoreCase(email)).isPresent();
    }

    @Test
    void pagesSendAStrictContentSecurityPolicy() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("script-src 'self'"),
                        org.hamcrest.Matchers.containsString("frame-ancestors 'none'"),
                        org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("unsafe-inline")))));
    }

    @Test
    void anonymousSessionsAreShortLivedUntilSomethingIsInTheCart() throws Exception {
        MvcResult home = mvc.perform(get("/")).andExpect(status().isOk()).andReturn();
        Cookie session = home.getResponse().getCookie("SESSION");
        assertThat(session).as("home page renders CSRF forms, so it needs a session").isNotNull();
        assertThat(maxInactive(session)).isEqualTo(2 * 3600);

        long variantId = jdbc.queryForObject("select id from product_variants where sku = 'TEE-WHT-M'", Long.class);
        jdbc.update("update product_variants set stock = 50 where id = ?", variantId);
        mvc.perform(post("/cart/add").with(csrf()).cookie(session).param("variantId", String.valueOf(variantId)))
                .andExpect(status().is3xxRedirection());
        assertThat(maxInactive(session)).isEqualTo(7 * 24 * 3600);
    }

    private Integer maxInactive(Cookie cookie) {
        String id = new String(java.util.Base64.getDecoder().decode(cookie.getValue()));
        return jdbc.queryForObject("select max_inactive_interval from spring_session where session_id = ?", Integer.class, id);
    }

    private MvcResult register(String email) throws Exception {
        return mvc.perform(post("/register").with(csrf())
                        .param("email", email)
                        .param("password", "correct-horse-battery")
                        .param("fullName", "Probe"))
                .andReturn();
    }
}
