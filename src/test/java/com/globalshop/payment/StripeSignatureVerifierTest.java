package com.globalshop.payment;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.HexFormat;

import org.junit.jupiter.api.Test;

class StripeSignatureVerifierTest {

    private static final String SECRET = "whsec_test_secret";
    private static final String PAYLOAD = "{\"id\":\"evt_1\",\"type\":\"checkout.session.completed\"}";

    private static String sign(long t, String payload, String secret) {
        return HexFormat.of().formatHex(StripeSignatureVerifier.hmac(secret, t + "." + payload));
    }

    @Test
    void acceptsValidSignature() {
        long t = 1_765_000_000L;
        String header = "t=" + t + ",v1=" + sign(t, PAYLOAD, SECRET) + ",v0=ignored";
        assertThat(StripeSignatureVerifier.verify(PAYLOAD, header, SECRET, 300, Instant.ofEpochSecond(t + 10))).isTrue();
    }

    @Test
    void acceptsWhenAnyOfSeveralV1Matches() {
        long t = 1_765_000_000L;
        String header = "t=" + t + ",v1=deadbeef,v1=" + sign(t, PAYLOAD, SECRET);
        assertThat(StripeSignatureVerifier.verify(PAYLOAD, header, SECRET, 300, Instant.ofEpochSecond(t))).isTrue();
    }

    @Test
    void rejectsTamperedPayload() {
        long t = 1_765_000_000L;
        String header = "t=" + t + ",v1=" + sign(t, PAYLOAD, SECRET);
        assertThat(StripeSignatureVerifier.verify(PAYLOAD.replace("evt_1", "evt_2"), header, SECRET, 300,
                Instant.ofEpochSecond(t))).isFalse();
    }

    @Test
    void rejectsWrongSecret() {
        long t = 1_765_000_000L;
        String header = "t=" + t + ",v1=" + sign(t, PAYLOAD, "whsec_other");
        assertThat(StripeSignatureVerifier.verify(PAYLOAD, header, SECRET, 300, Instant.ofEpochSecond(t))).isFalse();
    }

    @Test
    void rejectsReplayOutsideTolerance() {
        long t = 1_765_000_000L;
        String header = "t=" + t + ",v1=" + sign(t, PAYLOAD, SECRET);
        assertThat(StripeSignatureVerifier.verify(PAYLOAD, header, SECRET, 300, Instant.ofEpochSecond(t + 301))).isFalse();
    }

    @Test
    void rejectsMalformedHeader() {
        assertThat(StripeSignatureVerifier.verify(PAYLOAD, null, SECRET, 300, Instant.now())).isFalse();
        assertThat(StripeSignatureVerifier.verify(PAYLOAD, "garbage", SECRET, 300, Instant.now())).isFalse();
        assertThat(StripeSignatureVerifier.verify(PAYLOAD, "t=abc,v1=00", SECRET, 300, Instant.now())).isFalse();
    }
}
