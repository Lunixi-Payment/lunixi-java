package com.lunixi.sdk.payment;

import static org.junit.jupiter.api.Assertions.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.lunixi.sdk.LunixiClient;
import com.lunixi.sdk.LunixiConfig;
import com.lunixi.sdk.auth.CanonicalRequest;
import com.lunixi.sdk.auth.Ed25519KeyPair;
import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.json.Json;
import com.lunixi.sdk.paymentlink.CreatePaymentLinkRequest;
import com.lunixi.sdk.paymentlink.PaymentLinkValues;
import com.lunixi.sdk.subscription.SubscriptionEvents;
import com.lunixi.sdk.subscription.SubscriptionRouting;
import com.lunixi.sdk.subscription.SubscriptionRoutes;
import com.lunixi.sdk.support.OrderFixture;
import com.lunixi.sdk.support.RecordingTransport;

/** Routing pin ({@code routing}), {@code GET /payments/connections} and the connection event. */
class RoutingPinTest {
    static final String CONNECTION_UUID = "8b1f2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c4d";
    RecordingTransport transport;
    LunixiClient client;

    @BeforeEach void setup() {
        Ed25519KeyPair keys = Ed25519KeyPair.generate();
        transport = new RecordingTransport("/api/v1/auth/token", "fixture-only");
        client = LunixiClient.create(LunixiConfig.builder().baseUrl("https://gateway.invalid").keyId("test-key")
                .privateKey(keys.privateKeyPem()).transport(transport).maxRetries(0).build());
    }

    static Map<String, Object> raw(String method, Object... extra) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("paymentMethod", method);
        body.put("amount", "10000");
        body.put("currency", "TRY");
        body.put("orderId", "order-1");
        body.putAll(OrderFixture.withOrderDetails(Map.of(), "10000"));
        for (int i = 0; i < extra.length; i += 2) { body.put((String) extra[i], extra[i + 1]); }
        return body;
    }

    @Test void valuesMatchTheContract() {
        assertEquals(List.of("PREFER", "STRICT"), RoutingPinMode.ALL);
        assertEquals(List.of("APPLIED", "FALLBACK"), RoutingPinOutcome.ALL);
        assertEquals("payment.routing.pin_not_eligible", RoutingPinErrorCode.PIN_NOT_ELIGIBLE);
        assertEquals("installment.quote.pin_mismatch", RoutingPinErrorCode.INSTALLMENT_QUOTE_PIN_MISMATCH);
        assertEquals("payment.routing.pin_violation", RoutingPinErrorCode.PIN_VIOLATION);
        assertEquals(List.of("PROVIDER_CREDENTIAL", "BLOCK_PROVIDER", "PAYMENT_METHOD", "ENVIRONMENT"), RoutingPinMismatch.ALL);
        assertEquals("payment.connection.status_changed", PaymentConnectionEvents.STATUS_CHANGED);
        assertEquals(List.of("ACTIVE", "MAINTENANCE", "INACTIVE", "DELETED"), PaymentConnectionStatus.ALL);
        assertEquals(List.of("credentialId", "merchantId", "providerCode", "displayName", "environment", "status",
                "previousStatus"), PaymentConnectionStatusChanged.FIELDS);
        assertEquals(List.of("environment"), PaymentLinkValues.PAYMENT_LINK_CREATE_ONLY_FIELDS);
        assertEquals("subscription.routing_pin_blocked", SubscriptionEvents.ROUTING_PIN_BLOCKED);
        assertEquals(List.of("requested", "blocked"), SubscriptionRoutes.ROUTING_FIELDS);
        assertEquals(List.of("code", "reason", "at"), SubscriptionRoutes.ROUTING_BLOCK_FIELDS);
        assertEquals(List.of("subscriptionId", "invoiceId", "routing", "code", "reason", "blockedAt"),
                SubscriptionRoutes.ROUTING_PIN_BLOCKED_FIELDS);
        assertEquals(List.of("providerCode", "credentialId", "mode"), RoutingPin.FIELDS);
        assertTrue(PaymentMethod.DIRECT_METHOD_PAYMENT_FIELDS.contains("routing"));
        assertTrue(SplitPaymentValues.SPLIT_PAYMENT_LEG_FIELDS.contains("routing"));
    }

    @Test void anInvalidPinIsRefusedLocally() {
        assertThrows(ConfigurationException.class, () -> RoutingPin.credential("not-a-uuid"));
        assertThrows(ConfigurationException.class, () -> RoutingPin.provider("test_bank").withMode("ALWAYS"));
        assertThrows(ConfigurationException.class, () -> RoutingPin.require(Map.of("mode", "STRICT"), "routing"));
        assertThrows(ConfigurationException.class, () -> RoutingPin.require(Map.of("providerCode", "p", "x", "y"), "routing"));
        assertEquals(Map.of("credentialId", CONNECTION_UUID, "mode", "STRICT"),
                RoutingPin.credential(CONNECTION_UUID).withMode(RoutingPinMode.STRICT).toMap());
    }

    @Test void directPaymentPinRules() {
        Map<String, Object> wallet = raw("WALLET", "wallet", Map.of("providerCode", "wallet_a"), "routing", Map.of("providerCode", "wallet_b"));
        assertThrows(ConfigurationException.class, () -> client.payments().directMethodPayment(wallet, "persisted-operation-key-1"));
        Map<String, Object> transfer = raw("BANK_TRANSFER", "bankTransfer", Map.of("bankCode", "0062"), "routing", Map.of("credentialId", CONNECTION_UUID));
        assertThrows(ConfigurationException.class, () -> client.payments().directMethodPayment(transfer, "persisted-operation-key-1"));
        assertTrue(transport.apiCalls().isEmpty());
        Map<String, Object> body = DirectMethodPaymentRequest.create("10000", "TRY", "order-1")
                .withCard(Map.of("cardUserKey", "u", "cardToken", "t")).withRouting(RoutingPin.provider("test_bank")).toBody();
        assertEquals(Map.of("providerCode", "test_bank"), body.get("routing"));
    }

    @Test void installmentQuoteCarriesThePin() {
        Map<String, Object> body = InstallmentOptionsRequest.create("1000", "TRY").withRouting(RoutingPin.credential(CONNECTION_UUID)).toBody();
        assertEquals(Map.of("credentialId", CONNECTION_UUID), body.get("routing"));
    }

    @Test void connectionsAreListedWithASignedGet() {
        transport.enqueue(200, "{\"status\":\"success\",\"data\":{\"connections\":[]}}");
        client.payments().connections().list(PaymentMethod.QR);
        RecordingTransport.Call call = transport.onlyApiCall();
        assertEquals("GET", call.method);
        assertEquals("https://gateway.invalid/api/v1/payments/connections?paymentMethod=QR_CODE", call.url);
        assertNotNull(call.headers.get(CanonicalRequest.HEADER_SIGNATURE));
    }

    @Test void anInstallmentQuoteTheStrictTargetDoesNotOfferKeepsRoutingWithoutAnOutcome() {
        Map<String, Object> routing = new LinkedHashMap<>();
        routing.put("requested", Map.of("credentialId", CONNECTION_UUID, "mode", "STRICT"));
        routing.put("outcome", null);
        routing.put("reason", "MAINTENANCE");
        Map<String, Object> result = RoutingPin.result(Map.of("data", Map.of("binding", false, "routing", routing)));
        assertNull(result.get("outcome"));
        assertEquals("MAINTENANCE", result.get("reason"));
    }

    @SuppressWarnings("unchecked")
    @Test void aPaymentLinkPinIsCheckoutRouting() {
        Map<String, Object> body = CreatePaymentLinkRequest.fixed("SINGLE_USE", "1000", "TRY", "Order")
                .withRouting(RoutingPin.credential(CONNECTION_UUID)).withCheckout(true, List.of(), List.of()).toBody();
        assertFalse(body.containsKey("routing"));
        assertEquals(Map.of("credentialId", CONNECTION_UUID), ((Map<String, Object>) body.get("checkout")).get("routing"));
        transport.enqueue(200, "{\"status\":\"success\",\"data\":{\"id\":\"link-1\"}}");
        client.paymentLinks().update("link-1", 1, Map.of("checkout", Map.of("paymentMethods", List.of(),
                "routing", Map.of("credentialId", CONNECTION_UUID))));
        Map<String, Object> sent = (Map<String, Object>) Json.parse(transport.onlyApiCall().body);
        assertEquals(Map.of("credentialId", CONNECTION_UUID), ((Map<String, Object>) sent.get("checkout")).get("routing"));
        assertThrows(ConfigurationException.class, () -> client.paymentLinks().update("link-1", 1,
                Map.of("routing", Map.of("credentialId", CONNECTION_UUID))));
        assertThrows(ConfigurationException.class, () -> client.paymentLinks().update("link-1", 1,
                Map.of("checkout", Map.of("routing", Map.of("mode", "STRICT")))));
    }

    @Test void subscriptionUpdateRoutingSendsAPinOrNull() {
        String answer = "{\"status\":\"success\",\"data\":{\"id\":\"sub_1\",\"status\":\"PAST_DUE\",\"routing\":{"
                + "\"requested\":{\"providerCode\":null,\"credentialId\":\"" + CONNECTION_UUID + "\",\"mode\":\"STRICT\"},"
                + "\"blocked\":{\"code\":\"payment.routing.pin_not_eligible\",\"reason\":\"TWO_D_NOT_SUPPORTED\","
                + "\"at\":\"2026-11-25T10:00:00.000Z\"}}}}";
        transport.enqueue(200, answer);
        transport.enqueue(200, answer);
        Map<String, Object> subscription = client.subscriptions().updateRouting("sub_1",
                RoutingPin.credential(CONNECTION_UUID).withMode(RoutingPinMode.STRICT), "new account");
        client.subscriptions().updateRouting("sub_1", null, null);
        List<RecordingTransport.Call> calls = transport.apiCalls();
        assertEquals("POST", calls.get(0).method);
        assertEquals("https://gateway.invalid/api/v1/subscriptions/subscriptions/sub_1/routing", calls.get(0).url);
        assertEquals("{\"routing\":{\"credentialId\":\"" + CONNECTION_UUID + "\",\"mode\":\"STRICT\"},\"reason\":\"new account\"}",
                calls.get(0).body);
        assertEquals("{\"routing\":null}", calls.get(1).body);
        SubscriptionRouting routing = SubscriptionRouting.of(subscription);
        assertNotNull(routing);
        assertTrue(routing.blocked());
        assertEquals("payment.routing.pin_not_eligible", routing.blockCode());
        assertEquals(Map.of("credentialId", CONNECTION_UUID, "mode", "STRICT"), routing.requested());
        assertThrows(ConfigurationException.class, () -> client.subscriptions().updateRouting("sub_1", null, "x".repeat(501)));
    }

    @Test void routingResultPassesAnUnknownReasonThrough() {
        Map<String, Object> result = RoutingPin.result(Map.of("data", Map.of("routing", Map.of("outcome", "FALLBACK", "reason", "NEW_REASON"))));
        assertEquals("NEW_REASON", result.get("reason"));
        assertNull(RoutingPin.result(Map.of("data", Map.of("paymentId", "p"))));
    }
}
