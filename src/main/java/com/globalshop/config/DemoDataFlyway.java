package com.globalshop.config;

import java.util.Arrays;

import org.flywaydb.core.api.Location;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.flyway.autoconfigure.FlywayConfigurationCustomizer;
import org.springframework.stereotype.Component;

/**
 * Sample catalog ({@code db/demo/V2__demo_data.sql}) only when {@code SHOP_DEMO_DATA=true}, so a production
 * database starts empty. The file keeps version 2 and its original content (same checksum) so databases that already
 * ran it stay valid.
 * <p>
 * With demo data off, an applied V2 is "missing" locally; that is allowed, so an existing development database keeps
 * working (and keeps its sample products) without the flag. The other direction is not: turning demo data on for a
 * database that was created without it fails Flyway validation (V2 would run out of order), which is what keeps
 * sample products out of a real shop.
 */
@Component
public class DemoDataFlyway implements FlywayConfigurationCustomizer {

    private static final Logger log = LoggerFactory.getLogger(DemoDataFlyway.class);

    static final String DEMO_LOCATION = "classpath:db/demo";

    private final boolean demoData;
    private final String baseUrl;

    public DemoDataFlyway(@Value("${shop.demo-data:false}") boolean demoData,
                          @Value("${shop.base-url:}") String baseUrl) {
        this.demoData = demoData;
        this.baseUrl = baseUrl;
    }

    @Override
    public void customize(FluentConfiguration configuration) {
        if (!demoData) {
            configuration.ignoreMigrationPatterns("*:future", "versioned:missing");
            return;
        }
        // Same rule as PAYMENT_PROVIDER=mock: a public https site is a real shop.
        if (baseUrl.startsWith("https://")) {
            throw new IllegalStateException(
                    "SHOP_DEMO_DATA=true is refused because SHOP_BASE_URL is https (" + baseUrl + "): sample products "
                            + "would be sold in a real shop");
        }
        Location[] current = configuration.getLocations();
        Location[] locations = Arrays.copyOf(current, current.length + 1);
        locations[current.length] = new Location(DEMO_LOCATION);
        configuration.locations(locations);
        log.info("SHOP_DEMO_DATA=true: sample catalog migration ({}) enabled", DEMO_LOCATION);
    }
}
