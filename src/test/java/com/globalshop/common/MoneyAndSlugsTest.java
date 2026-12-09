package com.globalshop.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class MoneyAndSlugsTest {

    @Test
    void convertsToMinorUnits() {
        assertThat(Money.toMinorUnits(new BigDecimal("29.00"), "USD")).isEqualTo(2900);
        assertThat(Money.toMinorUnits(new BigDecimal("19.995"), "EUR")).isEqualTo(2000);
        assertThat(Money.toMinorUnits(new BigDecimal("1500"), "JPY")).isEqualTo(1500);
        assertThat(Money.toMinorUnits(new BigDecimal("1500.40"), "jpy")).isEqualTo(1500);
    }

    @Test
    void convertsFromMinorUnits() {
        assertThat(Money.fromMinorUnits(2999, "USD")).isEqualByComparingTo("29.99");
        assertThat(Money.fromMinorUnits(1500, "JPY")).isEqualByComparingTo("1500");
    }

    @Test
    void slugifies() {
        assertThat(Slugs.slugify("Organic Cotton Tee")).isEqualTo("organic-cotton-tee");
        assertThat(Slugs.slugify("  Crème Brûlée — Set!  ")).isEqualTo("creme-brulee-set");
        assertThat(Slugs.slugify("纯棉T恤")).isEqualTo("t");
        assertThat(Slugs.slugify("!!!")).startsWith("item-");
    }

    @Test
    void validatesCountries() {
        assertThat(Countries.isValid("US")).isTrue();
        assertThat(Countries.isValid("XX")).isFalse();
        assertThat(Countries.isValid(null)).isFalse();
    }
}
