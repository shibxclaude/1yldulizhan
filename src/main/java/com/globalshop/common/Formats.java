package com.globalshop.common;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Currency;
import java.util.Locale;

import org.springframework.stereotype.Component;

import com.globalshop.config.ShopProperties;

/** Formatting helpers for templates: {@code ${@fmt.money(amount, currency)}}. */
@Component("fmt")
public class Formats {

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneOffset.UTC);

    private final DateTimeFormatter adminDateTime;

    public Formats(ShopProperties props) {
        this.adminDateTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(props.zone());
    }

    public String money(BigDecimal amount, String currency) {
        if (amount == null) {
            return "";
        }
        Currency cur = Currency.getInstance(currency);
        NumberFormat nf = NumberFormat.getCurrencyInstance(Locale.US);
        nf.setCurrency(cur);
        nf.setMinimumFractionDigits(cur.getDefaultFractionDigits());
        nf.setMaximumFractionDigits(cur.getDefaultFractionDigits());
        return nf.format(amount);
    }

    public String dt(Instant instant) {
        return instant == null ? "" : DATE_TIME.format(instant) + " UTC";
    }

    /** Admin console: the shop's business time zone (SHOP_TIMEZONE), same as the dashboard's "today". */
    public String adminDt(Instant instant) {
        return instant == null ? "" : adminDateTime.format(instant);
    }

    public String country(String code) {
        if (code == null) {
            return "";
        }
        return Locale.of("", code).getDisplayCountry(Locale.ENGLISH);
    }
}
