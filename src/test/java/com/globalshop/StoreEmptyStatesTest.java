package com.globalshop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Empty list pages say why they are empty and never link back to themselves. Touches no SKUs; adds its own empty
 * category. (A catalog with no products at all is checked by hand: the shared test database has the sample catalog.)
 */
class StoreEmptyStatesTest extends PostgresIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    @Test
    void searchWithoutMatchesOffersTheFullCatalog() throws Exception {
        String html = page("/products?q=zzzz-no-such-thing");
        assertThat(html).contains("Nothing matches “zzzz-no-such-thing”").contains("Check the spelling")
                .contains("href=\"/products\"");
    }

    @Test
    void emptyCategoryOffersTheFullCatalog() throws Exception {
        jdbc.update("insert into categories (name, slug, sort_order) values ('Empty test', 'empty-state-test', 99) "
                + "on conflict (slug) do nothing");
        String html = page("/c/empty-state-test");
        assertThat(html).contains("This collection is empty for now").contains("href=\"/products\"");
    }

    @Test
    void pastTheLastPageLinksToPageOneNotToItself() throws Exception {
        String html = page("/products?page=99&sort=name");
        assertThat(html).contains("Past the last page").contains("Back to page 1")
                .contains("href=\"/products?q=&amp;sort=name\"")
                .doesNotContain("Nothing here yet");

        String search = page("/products?q=tee&page=99");
        assertThat(search).contains("Past the last page").contains("href=\"/products?q=tee&amp;sort=\"")
                .doesNotContain("Nothing matches");
    }

    private String page(String url) throws Exception {
        return mvc.perform(get(url)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }
}
