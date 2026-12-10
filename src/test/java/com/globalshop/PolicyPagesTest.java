package com.globalshop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.globalshop.config.PolicySettings;

import jakarta.servlet.http.Cookie;

/** Returns and privacy pages and the cookie notice. Touches no SKUs. */
class PolicyPagesTest extends PostgresIntegrationTest {

    @Autowired MockMvc mvc;

    @Test
    void policyPagesRenderTheConfiguredTermsWithoutCreatingASession() throws Exception {
        MvcResult returns = mvc.perform(get("/returns")).andExpect(status().isOk()).andReturn();
        String html = returns.getResponse().getContentAsString();
        assertThat(html).contains("Returns &amp; refunds").contains(">30</span> days from delivery");
        assertThat(returns.getResponse().getCookie("SESSION")).as("a policy page needs no session").isNull();

        MvcResult privacy = mvc.perform(get("/privacy")).andExpect(status().isOk()).andReturn();
        assertThat(privacy.getResponse().getContentAsString()).contains("id=\"cookies\"").contains("cookie_notice");
        assertThat(privacy.getResponse().getCookie("SESSION")).isNull();
    }

    @Test
    void cookieNoticeShowsUntilDismissedAndIsLinkedFromEveryStorePage() throws Exception {
        String fresh = mvc.perform(get("/products?q=tee")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(fresh).contains("data-cookie-note")
                .contains("name=\"next\" value=\"/products?q=tee\"")
                .contains("href=\"/returns\"").contains("href=\"/privacy\"");

        String dismissed = mvc.perform(get("/products").cookie(new Cookie("cookie_notice", "dismissed")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(dismissed).doesNotContain("data-cookie-note").contains("href=\"/privacy\"");
    }

    @Test
    void dismissingSetsAYearLongCookieAndReturnsToTheSamePage() throws Exception {
        MvcResult result = mvc.perform(get("/cookie-notice").param("next", "/products?q=tee"))
                .andExpect(redirectedUrl("/products?q=tee")).andReturn();
        String setCookie = result.getResponse().getHeader("Set-Cookie");
        assertThat(setCookie).startsWith("cookie_notice=dismissed").contains("Path=/").contains("Max-Age=31536000")
                .contains("SameSite=Lax");
        assertThat(result.getResponse().getCookie("SESSION")).isNull();
    }

    @Test
    void dismissingNeverRedirectsOffSite() throws Exception {
        for (String next : new String[] {"//evil.example/x", "https://evil.example", "/\\evil.example", "evil", ""}) {
            mvc.perform(get("/cookie-notice").param("next", next)).andExpect(redirectedUrl("/"));
        }
        mvc.perform(get("/cookie-notice")).andExpect(redirectedUrl("/"));
    }

    @Test
    void returnWindowMustCoverTheEuRightOfWithdrawal() {
        assertThat(new PolicySettings(" ", null).returnWindowDays()).isEqualTo(30);
        assertThat(new PolicySettings(" ", null).supportEmail()).isNull();
        assertThatThrownBy(() -> new PolicySettings(null, 7)).hasMessageContaining("RETURN_WINDOW_DAYS");
        assertThatThrownBy(() -> new PolicySettings("support", 30)).hasMessageContaining("SHOP_SUPPORT_EMAIL");
    }
}
