package com.globalshop.common;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class Countries {

    public record Country(String code, String name) {
    }

    private static final List<Country> ALL = Locale.getISOCountries(Locale.IsoCountryCode.PART1_ALPHA2).stream()
            .map(code -> new Country(code, Locale.of("", code).getDisplayCountry(Locale.ENGLISH)))
            .sorted(Comparator.comparing(Country::name))
            .toList();

    private Countries() {
    }

    public static List<Country> all() {
        return ALL;
    }

    public static boolean isValid(String code) {
        return code != null && ALL.stream().anyMatch(c -> c.code().equals(code));
    }
}
