package com.globalshop.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ShopPropertiesTest {

    private static ShopProperties props(String baseUrl, String provider) {
        return new ShopProperties("Shop", baseUrl, "USD", null, null, null, null,
                new ShopProperties.Payment(provider, null));
    }

    @Test
    void paymentProviderMustBeSetExplicitly() {
        assertThatThrownBy(() -> props("http://localhost:8080", "")).hasMessageContaining("must be set");
        assertThatThrownBy(() -> props("http://localhost:8080", null)).hasMessageContaining("must be set");
        assertThatThrownBy(() -> props("http://localhost:8080", "paypal")).hasMessageContaining("Unknown");
    }

    @Test
    void mockIsRefusedOnHttpsSite() {
        assertThatThrownBy(() -> props("https://shop.example", "mock")).hasMessageContaining("refused");
        assertThatCode(() -> props("https://shop.example", "stripe")).doesNotThrowAnyException();
        assertThatCode(() -> props("http://localhost:8080", "mock")).doesNotThrowAnyException();
    }
}
