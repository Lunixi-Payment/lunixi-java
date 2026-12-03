package com.lunixi.sdk.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.security.Signature;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import com.lunixi.sdk.LunixiClient;
import com.lunixi.sdk.LunixiConfig;
import com.lunixi.sdk.auth.CanonicalRequest;
import com.lunixi.sdk.auth.Ed25519KeyPair;
import com.lunixi.sdk.auth.Ed25519Signer;
import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.json.Json;
import com.lunixi.sdk.support.RecordingTransport;

/** Refund to wallet and its read-only eligibility check. Mirrors {@code node/test/refund-to-wallet.test.js}. */
class RefundToWalletTest {
    static final String ATTEMPT = "persisted-refund-attempt-1";
    static final String INTENT = "pi_01HZX";
    RecordingTransport transport;
    LunixiClient client;
    Ed25519KeyPair keys;

    @BeforeEach
    void setup() {
        keys = Ed25519KeyPair.generate();
        transport = new RecordingTransport("/api/v1/auth/token", "fixture-only");
        client = LunixiClient.create(LunixiConfig.builder().baseUrl("https://gateway.invalid").keyId("test-key")
                .privateKey(keys.privateKeyPem()).transport(transport).maxRetries(0).build());
    }

    void assertSigned(RecordingTransport.Call call, String path) throws Exception {
        String canonical = CanonicalRequest.build("POST", path, call.headers.get(CanonicalRequest.HEADER_DATE),
                call.headers.get(CanonicalRequest.HEADER_NONCE), call.headers.get(CanonicalRequest.HEADER_DIGEST));
        Signature verifier = Signature.getInstance("Ed25519");
        verifier.initVerify(Ed25519Signer.publicKeyFrom(keys.publicKeyPem()));
        verifier.update(canonical.getBytes(StandardCharsets.UTF_8));
        assertTrue(verifier.verify(Base64.getDecoder().decode(call.headers.get(CanonicalRequest.HEADER_SIGNATURE))), path);
    }

    static void assertRefused(Executable run, String fragment) {
        ConfigurationException refused = assertThrows(ConfigurationException.class, run, fragment);
        assertTrue(refused.getMessage().contains(fragment), refused.getMessage() + " / expected: " + fragment);
    }

    @Test
    void theFieldListsAndValuesMatchTheGateway() {
        assertEquals(List.of("amount", "reason", "programId", "customerId"), RefundToWallet.FIELDS);
        assertEquals(List.of("customerId", "programId"), RefundToWallet.ELIGIBILITY_FIELDS);
        assertEquals(List.of("STRONG", "WEAK", "NONE"), RefundToWallet.MatchStrength.ALL);
        assertTrue(RefundToWallet.EligibilityReason.ALL.contains("WALLET_REQUIRES_LIVE_PAYMENT"));
        assertEquals("payment.refund.wallet_partial_unsupported", RefundToWallet.WALLET_PARTIAL_REFUND_UNSUPPORTED);
    }

    @Test
    void refundToWalletIsSignedWithTheKeyAndTheGivenFields() throws Exception {
        transport.enqueue(200, "{\"data\":{\"id\":\"pi_01HZX\",\"status\":\"REFUNDED\"}}");
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("amount", "1500");
        request.put("reason", "store credit");
        request.put("programId", "wp_1");
        request.put("customerId", "cust_10241");
        client.payments().refundToWallet(INTENT, request, ATTEMPT);
        var call = transport.onlyApiCall();
        String path = "/api/v1/payments/" + INTENT + "/refund-to-wallet";
        assertEquals("https://gateway.invalid" + path, call.url);
        assertEquals(request, new LinkedHashMap<>(Json.parseObject(call.body)));
        assertEquals(ATTEMPT, call.headers.get("Idempotency-Key"));
        assertEquals(CanonicalRequest.digestForBody(call.body), call.headers.get(CanonicalRequest.HEADER_DIGEST));
        assertSigned(call, path);
    }

    @Test
    void withoutAnAmountNoBodyIsSent() throws Exception {
        transport.enqueue(200, "{\"data\":{\"id\":\"pi_01HZX\"}}");
        client.payments().refundToWallet(INTENT, null, ATTEMPT);
        var call = transport.onlyApiCall();
        assertNull(call.body);
        assertSigned(call, "/api/v1/payments/" + INTENT + "/refund-to-wallet");
    }

    @Test
    void eligibilityPostsTheCustomerIdWithoutAKey() throws Exception {
        transport.enqueue(200, "{\"data\":{\"eligible\":true,\"matchedBy\":\"CUSTOMER_ID\",\"matchStrength\":\"STRONG\","
                + "\"maskedTarget\":\"A*** L***\",\"defaultDestination\":\"CARD\",\"reason\":\"MATCHED\"}}");
        transport.enqueue(200, "{\"data\":{\"eligible\":false,\"defaultDestination\":\"CARD\",\"reason\":\"NO_CANDIDATE\"}}");
        Map<String, Object> answer = client.payments().refundToWalletEligibility(INTENT, Map.of("customerId", "cust_10241"));
        assertEquals("CARD", ((Map<?, ?>) answer.get("data")).get("defaultDestination"));
        client.payments().refundToWalletEligibility(INTENT, null);
        var calls = transport.apiCalls();
        String path = "/api/v1/payments/" + INTENT + "/refund-to-wallet/eligibility";
        assertEquals("https://gateway.invalid" + path, calls.get(0).url);
        assertEquals(Map.of("customerId", "cust_10241"), Json.parseObject(calls.get(0).body));
        assertNull(calls.get(0).headers.get("Idempotency-Key"));
        assertEquals("{}", calls.get(1).body);
        assertSigned(calls.get(0), path);
        assertSigned(calls.get(1), path);
    }

    @Test
    void refundToWalletCallsAreCheckedBeforeSending() {
        PaymentsClient p = client.payments();
        assertThrows(IllegalArgumentException.class, () -> p.refundToWallet(INTENT, Map.of("amount", "1500"), null));
        assertThrows(IllegalArgumentException.class, () -> p.refundToWallet(INTENT, Map.of("amount", "1500"), "short"));
        assertRefused(() -> p.refundToWallet(INTENT, Map.of("amount", 1500), ATTEMPT), "positive canonical minor-unit");
        assertRefused(() -> p.refundToWallet(INTENT, Map.of("amount", "0"), ATTEMPT), "positive canonical minor-unit");
        assertRefused(() -> p.refundToWallet(INTENT, Map.of("amount", "15.00"), ATTEMPT), "positive canonical minor-unit");
        assertRefused(() -> p.refundToWallet(INTENT, Map.of("phone", "+905551112233"), ATTEMPT), "does not accept phone");
        assertRefused(() -> p.refundToWallet(INTENT, Map.of("paymentIntentId", INTENT), ATTEMPT),
                "does not accept paymentIntentId");
        assertRefused(() -> p.refundToWallet(INTENT, Map.of("customerId", " "), ATTEMPT), "customerId must be a non-empty string");
        assertRefused(() -> p.refundToWallet(INTENT, Map.of("programId", 7), ATTEMPT), "programId must be a non-empty string");
        assertThrows(IllegalArgumentException.class, () -> p.refundToWallet("", Map.of(), ATTEMPT));
        assertRefused(() -> p.refundToWalletEligibility(INTENT, Map.of("amount", "1500")), "does not accept amount");
        assertRefused(() -> p.refundToWalletEligibility(INTENT, Map.of("customerId", "")),
                "customerId must be a non-empty string");
        assertTrue(transport.apiCalls().isEmpty());
    }
}
