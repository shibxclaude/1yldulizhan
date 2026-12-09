package com.globalshop.common;

import java.text.Normalizer;
import java.util.Locale;
import java.util.UUID;

public final class Slugs {

    private Slugs() {
    }

    public static String slugify(String input) {
        if (input == null) {
            return randomSlug();
        }
        String s = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-+)|(-+$)", "");
        if (s.length() > 120) {
            s = s.substring(0, 120).replaceAll("-+$", "");
        }
        return s.isEmpty() ? randomSlug() : s;
    }

    private static String randomSlug() {
        return "item-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
