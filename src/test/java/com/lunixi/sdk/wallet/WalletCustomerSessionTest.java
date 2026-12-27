package com.lunixi.sdk.wallet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.Signature;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import com.lunixi.sdk.LunixiClient;
import com.lunixi.sdk.LunixiConfig;
import com.lunixi.sdk.auth.CanonicalRequest;
import com.lunixi.sdk.auth.Ed25519KeyPair;
import com.lunixi.sdk.auth.Ed25519Signer;
import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.exception.LunixiApiException;
import com.lunixi.sdk.exception.WalletCustomerRefreshReusedException;
import com.lunixi.sdk.exception.WalletCustomerRevokeIncompleteException;
import com.lunixi.sdk.exception.WalletCustomerSessionBindingException;
import com.lunixi.sdk.exception.WalletCustomerSessionException;
import com.lunixi.sdk.exception.WalletCustomerSessionExpiredException;
import com.lunixi.sdk.exception.WalletCustomerSessionNotIssuedException;
import com.lunixi.sdk.exception.WalletCustomerUpstreamException;
import com.lunixi.sdk.http.HttpResult;
import com.lunixi.sdk.http.HttpTransport;
import com.lunixi.sdk.http.Route;
import com.lunixi.sdk.json.Json;

/**
 * Wallet customer session + portal BFF client: route tables, Bearer + signature, signed DELETE with a query, local
 * checks, typed errors, single-send rules, the token store contract and single-flight refresh. Mirrors
 * {@code node/test/wallet-customer-session.test.js}; nothing reaches the network.
 */
class WalletCustomerSessionTest {

    static final String GATEWAY = "https://gateway.invalid";
    static final String TOKEN_PATH = "/api/v1/auth/token";
    static final String MERCHANT_TOKEN = "fixture-merchant-token";
    static final String REFRESH_PATH = "/api/v1/wallet/customer-sessions/refresh";
    static final String PROGRAM = "10000000-0000-4000-8000-000000000001";
    static final String CHALLENGE = "b0000000-0000-4000-8000-00000000000b";
    static final String OPERATION = "50000000-0000-4000-8000-000000000005";
    static final String ACCOUNT = "40000000-0000-4000-8000-000000000004";
    static final String QR = "70000000-0000-4000-8000-000000000007";
    static final String LOYALTY = "c0000000-0000-4000-8000-00000000000c";
    static final String CHANGE = "e0000000-0000-4000-8000-00000000000e";
    static final String CUSTOMER_KEY = PROGRAM + ":cust-1";

    /** One recorded request. */
    record Call(String method, String url, Map<String, String> headers, String body) {
        String path() {
            return URI.create(url).getRawPath();
        }

        String target() {
            return url.substring(GATEWAY.length());
        }

        Map<String, String> query() {
            Map<String, String> out = new LinkedHashMap<>();
            String raw = URI.create(url).getRawQuery();
            if (raw != null) {
                for (String pair : raw.split("&")) {
                    String[] parts = pair.split("=", 2);
                    out.put(java.net.URLDecoder.decode(parts[0], StandardCharsets.UTF_8),
                            java.net.URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
                }
            }
            return out;
        }

        String bearer() {
            return headers.get("Authorization").replaceFirst("^Bearer ", "");
        }

        boolean isRefresh() {
            return path().equals(REFRESH_PATH);
        }
    }

    /** Answers the token exchange itself and every other request through a responder; thread-safe. */
    static final class Gateway implements HttpTransport {
        final List<Call> calls = Collections.synchronizedList(new ArrayList<>());
        final List<Call> tokenCalls = Collections.synchronizedList(new ArrayList<>());
        final Function<Call, HttpResult> responder;

        Gateway(Function<Call, HttpResult> responder) {
            this.responder = responder;
        }

        @Override
        public HttpResult send(String method, String url, Map<String, String> headers, String body,
                               Duration timeout) {
            Call call = new Call(method, url, Map.copyOf(headers), body);
            if (call.path().equals(TOKEN_PATH)) {
                tokenCalls.add(call);
                return new HttpResult(200, Map.of(), "{\"status\":\"success\",\"code\":\"SUCCESS\",\"data\":"
                        + "{\"access_token\":\"" + MERCHANT_TOKEN + "\",\"token_type\":\"Bearer\",\"expires_in\":1800}}");
            }
            calls.add(call);
            return responder.apply(call);
        }

        List<Call> snapshot() {
            synchronized (calls) {
                return List.copyOf(calls);
            }
        }
    }

    final Ed25519KeyPair keys = Ed25519KeyPair.generate();

    WalletClient wallet(Gateway gateway) {
        return LunixiClient.create(LunixiConfig.builder().baseUrl(GATEWAY).keyId("test-key")
                .privateKey(keys.privateKeyPem()).transport(gateway).maxRetries(2).build()).wallet();
    }

    static HttpResult ok(Object data) {
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("status", "success");
        envelope.put("code", "SUCCESS");
        envelope.put("data", data);
        return new HttpResult(200, Map.of("x-request-id", "req_test"), Json.stringify(envelope));
    }

    static HttpResult ok() {
        return ok(Map.of());
    }

    static HttpResult error(int status, String code) {
        return new HttpResult(status, Map.of("x-request-id", "req_test"),
                "{\"code\":\"" + code + "\",\"message\":\"refused\"}");
    }

    static long now() {
        return System.currentTimeMillis() / 1000L;
    }

    static Map<String, Object> issued(int n) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("tokenType", "Bearer");
        out.put("accessToken", "at_cust_access_" + n);
        out.put("refreshToken", "at_custr_refresh_" + n);
        out.put("sessionId", "cs_session_1");
        out.put("expiresIn", 900L);
        out.put("refreshExpiresAt", now() + 30 * 86400L);
        return out;
    }

    static WalletCustomerSessionRecord stored(int n, long expiresAt) {
        return new WalletCustomerSessionRecord("at_cust_access_" + n, "at_custr_refresh_" + n, "cs_session_1",
                expiresAt, now() + 30 * 86400L);
    }

    static WalletCustomerSessionRecord stored(int n) {
        return stored(n, now() + 900);
    }

    static Map<String, Object> map(Object... pairs) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            out.put((String) pairs[i], pairs[i + 1]);
        }
        return out;
    }

    static Map<String, Object> target() {
        return map("programId", PROGRAM, "externalCustomerId", "cust-1", "clientInstanceId", "wp-7f3c9a1e2b4d");
    }

    static Map<String, Object> start() {
        Map<String, Object> out = target();
        out.put("clientLabel", "Mağaza: example.com");
        out.put("locale", "tr");
        return out;
    }

    static Map<String, Object> with(Map<String, Object> base, Object... pairs) {
        Map<String, Object> out = new LinkedHashMap<>(base);
        out.putAll(map(pairs));
        return out;
    }

    /** Verifies the call the way the gateway's signature guard does: canonical string over path + query and digest. */
    void assertVerifies(Call call) throws Exception {
        String digest = call.headers().get(CanonicalRequest.HEADER_DIGEST);
        if (call.body() != null) {
            assertEquals(CanonicalRequest.digestForBody(call.body()), digest, call.url());
        } else {
            assertNull(digest, call.url());
        }
        String canonical = CanonicalRequest.build(call.method(), call.target(),
                call.headers().get(CanonicalRequest.HEADER_DATE), call.headers().get(CanonicalRequest.HEADER_NONCE),
                digest);
        Signature verifier = Signature.getInstance("Ed25519");
        verifier.initVerify(Ed25519Signer.publicKeyFrom(keys.publicKeyPem()));
        verifier.update(canonical.getBytes(StandardCharsets.UTF_8));
        assertTrue(verifier.verify(Base64.getDecoder().decode(call.headers().get(CanonicalRequest.HEADER_SIGNATURE))),
                call.method() + " " + call.url());
        assertEquals("test-key", call.headers().get(CanonicalRequest.HEADER_KEY_ID));
    }

    static void assertRefused(Executable run, String fragment) {
        ConfigurationException refused = assertThrows(ConfigurationException.class, run, fragment);
        assertTrue(refused.getMessage().contains(fragment), refused.getMessage() + " / expected: " + fragment);
    }

    // ── Route tables ─────────────────────────────────────────────────────────

    @Test
    void theCustomerSessionRoutesMatchTheGatewayContract() {
        Route start = WalletRoutes.route("startCustomerSession");
        assertEquals("POST", start.method());
        assertEquals("/api/v1/wallet/customer-sessions", start.path());
        assertTrue(start.idempotencyKey());
        assertEquals(List.of("programId", "externalCustomerId", "clientInstanceId", "clientLabel", "locale"),
                start.required());
        assertEquals(List.of("password"), start.optional());
        Route resend = WalletRoutes.route("resendCustomerSession");
        assertEquals(Route.KeyRule.OPTIONAL, resend.keyRule());
        assertEquals(List.of("programId", "externalCustomerId", "clientInstanceId", "challengeId"),
                resend.required());
        assertEquals(List.of("locale"), resend.optional());
        Route complete = WalletRoutes.route("completeCustomerSession");
        assertEquals(Route.KeyRule.OPTIONAL, complete.keyRule());
        assertEquals(List.of("programId", "externalCustomerId", "clientInstanceId", "challengeId", "code"),
                complete.required());
        assertEquals(List.of("newPassword", "locale"), complete.optional());
        Route refresh = WalletRoutes.route("refreshCustomerSession");
        assertEquals(REFRESH_PATH, refresh.path());
        assertEquals(Route.KeyRule.NONE, refresh.keyRule());
        assertEquals(List.of("refreshToken"), refresh.required());
        Route revoke = WalletRoutes.route("revokeCustomerSession");
        assertEquals("DELETE", revoke.method());
        assertEquals(List.of("programId", "externalCustomerId", "clientInstanceId", "reason"), revoke.query());
        assertEquals(List.of("programId", "externalCustomerId", "clientInstanceId"),
                WalletRoutes.checks("revokeCustomerSession").requiredQuery());
        assertFalse(revoke.hasBody(), "no body");
        assertTrue(WalletRoutes.route("createEndUser").optional().contains("customerContact"));
        assertEquals(List.of("USER_DELETED", "WALLET_DETACHED", "CREDENTIALS_CHANGED"),
                WalletValues.CustomerSessionRevokeReason.ALL);
        for (String name : List.of("startCustomerSession", "resendCustomerSession", "completeCustomerSession")) {
            for (String forbidden : List.of("otpChannel", "channel", "endUserId", "customerIdentityId", "tenantId",
                    "storeDisplayName")) {
                assertFalse(WalletRoutes.route(name).bodyFields().contains(forbidden), name + " " + forbidden);
            }
        }
    }

    @Test
    void thePortalRoutesNeverTakeAnEndUserIdOrAnOtpChannel() {
        assertEquals(33, WalletPortalRoutes.ROUTES.size());
        WalletPortalRoutes.ROUTES.forEach((name, route) -> {
            assertTrue(route.path().startsWith("/api/portal/v1/wallet/"), name);
            for (String forbidden : List.of("endUserId", "otpChannel", "otpDestination", "customerIdentityId")) {
                assertFalse(route.bodyFields().contains(forbidden) || route.query().contains(forbidden),
                        name + " " + forbidden);
            }
        });
        assertEquals("/api/portal/v1/wallet/me/operations/:operationId/step-up",
                WalletPortalRoutes.route("startOperationStepUp").path());
        assertEquals("/api/portal/v1/wallet/me/qr/pay/:qrId/complete", WalletPortalRoutes.route("completeQrPay").path());
        assertEquals("DELETE", WalletPortalRoutes.route("revokePaymentCode").method());
        assertEquals(Route.KeyRule.OPTIONAL, WalletPortalRoutes.route("startPhoneVerification").keyRule());
        assertEquals(WalletPortalRoutes.PHONE_VERIFICATION_KEY_PATTERN,
                WalletPortalRoutes.checks("startPhoneVerification").keyPattern());
        Route startEmail = WalletPortalRoutes.route("startEmailChange");
        assertEquals("POST", startEmail.method());
        assertEquals("/api/portal/v1/wallet/auth/email-change", startEmail.path());
        assertTrue(startEmail.idempotencyKey());
        assertEquals(WalletPortalRoutes.CONTACT_CHANGE_KEY_PATTERN,
                WalletPortalRoutes.checks("startEmailChange").keyPattern());
        assertEquals("/api/portal/v1/wallet/auth/email-change/:changeId",
                WalletPortalRoutes.route("getEmailChange").path());
        assertEquals("/api/portal/v1/wallet/auth/email-change/:changeId/resend",
                WalletPortalRoutes.route("resendEmailChange").path());
        assertEquals("/api/portal/v1/wallet/auth/email-change/:changeId/current",
                WalletPortalRoutes.route("verifyCurrentEmailChange").path());
        assertEquals("/api/portal/v1/wallet/auth/email-change/:changeId/complete",
                WalletPortalRoutes.route("completeEmailChange").path());
        for (String name : List.of("getEmailChange", "resendEmailChange", "verifyCurrentEmailChange",
                "completeEmailChange")) {
            assertFalse(WalletPortalRoutes.route(name).idempotencyKey(), name);
        }
    }

    // ── Local validation ─────────────────────────────────────────────────────

    @Test
    void customerSessionFieldsAreCheckedBeforeAnythingIsSent() {
        Gateway gateway = new Gateway(call -> ok());
        WalletCustomerSessions s = wallet(gateway).customerSessions();
        assertRefused(() -> s.start(start(), null), "Idempotency-Key is required");
        assertRefused(() -> s.start(with(start(), "clientLabel", "<script>"), "k1"), "clientLabel has an invalid format");
        assertRefused(() -> s.start(with(start(), "clientLabel", "a"), "k1"), "clientLabel has an invalid format");
        assertRefused(() -> s.start(with(start(), "clientLabel", "-shop"), "k1"), "clientLabel has an invalid format");
        assertRefused(() -> s.start(with(start(), "clientLabel", "Shop\nexample"), "k1"),
                "clientLabel has an invalid format");
        assertRefused(() -> s.start(with(start(), "clientLabel", "Shop \"x\""), "k1"),
                "clientLabel has an invalid format");
        assertRefused(() -> s.start(with(start(), "clientLabel", "S".repeat(65)), "k1"),
                "clientLabel has an invalid format");
        assertRefused(() -> s.start(with(start(), "clientInstanceId", "short"), "k1"),
                "clientInstanceId has an invalid format");
        assertRefused(() -> s.start(with(start(), "clientInstanceId", ".wp-7f3c9a1e"), "k1"),
                "clientInstanceId has an invalid format");
        assertRefused(() -> s.start(with(start(), "clientInstanceId", "wp 7f3c9a1e2b"), "k1"),
                "clientInstanceId has an invalid format");
        assertRefused(() -> s.start(with(start(), "clientInstanceId", "w".repeat(129)), "k1"),
                "clientInstanceId has an invalid format");
        assertRefused(() -> s.start(with(start(), "locale", "Turkish"), "k1"), "locale has an invalid format");
        assertRefused(() -> s.start(with(start(), "programId", "not-a-uuid"), "k1"), "programId has an invalid format");
        assertRefused(() -> s.start(with(start(), "externalCustomerId", "x".repeat(129)), "k1"),
                "externalCustomerId must be at most 128");
        assertRefused(() -> s.start(with(start(), "password", "p".repeat(257)), "k1"), "password must be at most 256");
        assertRefused(() -> s.start(with(start(), "otpChannel", "SMS"), "k1"), "does not accept otpChannel");
        assertRefused(() -> s.start(with(start(), "endUserId", OPERATION), "k1"), "does not accept endUserId");
        assertRefused(() -> s.start(with(start(), "storeDisplayName", "Shop"), "k1"),
                "does not accept storeDisplayName");
        assertRefused(() -> s.start(start(), "k1", "not-an-ip"), "endUserIp");
        assertRefused(() -> s.start(start(), "k1", "example.com"), "endUserIp");
        assertRefused(() -> s.resend(with(target(), "challengeId", "abc")), "challengeId has an invalid format");
        assertRefused(() -> s.complete(with(target(), "challengeId", CHALLENGE, "code", "12a456")),
                "code has an invalid format");
        assertRefused(() -> s.complete(with(target(), "challengeId", CHALLENGE, "code", "123")),
                "code has an invalid format");
        assertRefused(() -> s.complete(with(target(), "challengeId", CHALLENGE, "code", "12345678901")),
                "code has an invalid format");
        assertRefused(() -> s.complete(with(target(), "challengeId", CHALLENGE, "code", 123456L)),
                "code must be a string");
        assertRefused(() -> s.complete(with(target(), "challengeId", CHALLENGE, "code", "123456", "newPassword",
                "short")), "newPassword must be at least 8");
        assertRefused(() -> s.complete(with(target(), "challengeId", CHALLENGE)), "requires code");
        assertRefused(() -> s.refresh("at_cust_access_not_refresh"), "refreshToken has an invalid format");
        assertRefused(() -> s.revoke(map("programId", PROGRAM, "externalCustomerId", "cust-1")),
                "requires clientInstanceId");
        assertRefused(() -> s.revoke(with(target(), "reason", "LOGOUT")),
                "reason must be one of USER_DELETED, WALLET_DETACHED, CREDENTIALS_CHANGED");
        assertTrue(gateway.calls.isEmpty() && gateway.tokenCalls.isEmpty(), "nothing is sent");
    }

    @Test
    void resendAndCompleteSendAKeyOnlyWhenGiven() {
        Gateway gateway = new Gateway(call -> ok());
        WalletCustomerSessions s = wallet(gateway).customerSessions();
        s.resend(with(target(), "challengeId", CHALLENGE), "resend-1", null);
        s.resend(with(target(), "challengeId", CHALLENGE));
        s.complete(with(target(), "challengeId", CHALLENGE, "code", "123456"), "complete-1", null);
        s.refresh("at_custr_refresh_1");
        List<Call> calls = gateway.snapshot();
        assertEquals("resend-1", calls.get(0).headers().get("Idempotency-Key"));
        assertNull(calls.get(1).headers().get("Idempotency-Key"));
        assertEquals("complete-1", calls.get(2).headers().get("Idempotency-Key"));
        assertNull(calls.get(3).headers().get("Idempotency-Key"), "a refresh takes no key");
    }

    @Test
    void customerContactIsOnlyAnEmailWithExternalCustomerIdAndAPersonalAccount() {
        Gateway gateway = new Gateway(call -> ok());
        WalletEndUsers endUsers = wallet(gateway).endUsers();
        Map<String, Object> base = map("programId", PROGRAM, "accountType", "PERSONAL", "phone", "+905301234567",
                "externalCustomerId", "cust-1");
        assertRefused(() -> endUsers.create(with(base, "customerContact", map("email", "ayse@example.com", "phone",
                "+90")), "eu-1"), "customerContact does not accept phone");
        assertRefused(() -> endUsers.create(with(base, "customerContact", map("email", "not-an-email")), "eu-1"),
                "customerContact.email");
        assertRefused(() -> endUsers.create(with(base, "customerContact", map("email", "a".repeat(150)
                + "@example.com")), "eu-1"), "customerContact.email");
        assertRefused(() -> endUsers.create(with(base, "customerContact", "ayse@example.com"), "eu-1"),
                "customerContact must be an object");
        Map<String, Object> noExternal = with(base, "customerContact", map("email", "ayse@example.com"));
        noExternal.remove("externalCustomerId");
        assertRefused(() -> endUsers.create(noExternal, "eu-1"), "requires externalCustomerId with customerContact");
        assertRefused(() -> endUsers.create(with(base, "accountType", "BUSINESS", "customerContact",
                map("email", "ayse@example.com")), "eu-1"), "only with accountType PERSONAL");
        assertTrue(gateway.calls.isEmpty());
        endUsers.create(with(base, "customerContact", map("email", "  ayse@example.com ")), "eu-1");
        assertEquals(Map.of("email", "ayse@example.com"),
                Json.parseObject(gateway.snapshot().get(0).body()).get("customerContact"));
    }

    @Test
    void trimmedFieldsTheEndUserIpHeaderAndASignedRevokeQuery() throws Exception {
        Gateway gateway = new Gateway(call -> ok());
        WalletCustomerSessions s = wallet(gateway).customerSessions();
        s.start(with(start(), "externalCustomerId", "  cust-1 ", "clientLabel", " Mağaza: example.com "), "start-1",
                "2001:db8::1");
        Call startCall = gateway.snapshot().get(0);
        Map<String, Object> body = Json.parseObject(startCall.body());
        assertEquals("cust-1", body.get("externalCustomerId"));
        assertEquals("Mağaza: example.com", body.get("clientLabel"));
        assertEquals("2001:db8::1", startCall.headers().get("X-Lunixi-End-User-Ip"));
        assertEquals("start-1", startCall.headers().get("Idempotency-Key"));
        s.revoke(with(target(), "reason", WalletValues.CustomerSessionRevokeReason.CREDENTIALS_CHANGED), "203.0.113.10");
        Call revoke = gateway.snapshot().get(1);
        assertEquals("DELETE", revoke.method());
        assertNull(revoke.body());
        assertEquals("/api/v1/wallet/customer-sessions", revoke.path());
        assertEquals(with(target(), "reason", "CREDENTIALS_CHANGED"), new LinkedHashMap<>(revoke.query()));
        for (Call call : gateway.snapshot()) {
            assertVerifies(call);
            assertEquals("Bearer " + MERCHANT_TOKEN, call.headers().get("Authorization"));
        }
    }

    // ── Typed errors and single send ─────────────────────────────────────────

    @Test
    void completeIsSentOnceAndNotIssuedIsTyped() {
        Gateway gateway = new Gateway(call -> error(503, "WALLET_CUSTOMER_SESSION_NOT_ISSUED"));
        WalletCustomerSessions s = wallet(gateway).customerSessions();
        WalletCustomerSessionNotIssuedException error = assertThrows(WalletCustomerSessionNotIssuedException.class,
                () -> s.complete(with(target(), "challengeId", CHALLENGE, "code", "123456"), "complete-1", null));
        assertEquals(503, error.statusCode());
        assertEquals(Optional.of("WALLET_CUSTOMER_SESSION_NOT_ISSUED"), error.code());
        assertEquals(1, gateway.calls.size(), "a consumed code is never re-sent, even with a key and maxRetries");
    }

    @Test
    void revokeIncompleteIsTyped() {
        Gateway gateway = new Gateway(call -> error(503, "WALLET_CUSTOMER_REVOKE_INCOMPLETE"));
        assertThrows(WalletCustomerRevokeIncompleteException.class,
                () -> wallet(gateway).customerSessions().revoke(with(target(), "reason", "USER_DELETED")));
        assertEquals(1, gateway.calls.size());
    }

    @Test
    void anUpstreamErrorIsATypedServiceErrorThatIsNotRetried() {
        Gateway gateway = new Gateway(call -> error(502, "AUTH_UPSTREAM_ERROR"));
        WalletCustomerUpstreamException error = assertThrows(WalletCustomerUpstreamException.class,
                () -> wallet(gateway).customerSessions().start(start(), "start-1"));
        assertEquals(502, error.statusCode());
        assertFalse(error.retryable());
        assertFalse(error.sessionEnded());
        assertEquals(1, gateway.calls.size(), "not retried, even with a key and maxRetries 2");

        Gateway refreshing = new Gateway(call -> call.isRefresh() ? error(502, "AUTH_UPSTREAM_ERROR") : ok());
        InMemoryWalletCustomerTokenStore store = new InMemoryWalletCustomerTokenStore();
        store.set(CUSTOMER_KEY, stored(1, now() - 1));
        WalletCustomerUpstreamException viaPortal = assertThrows(WalletCustomerUpstreamException.class,
                () -> wallet(refreshing).portal(CUSTOMER_KEY, store).getMe());
        assertEquals(CUSTOMER_KEY, viaPortal.customerKey());
        assertEquals("at_custr_refresh_1", store.get(CUSTOMER_KEY).orElseThrow().refreshToken(), "the record is kept");
    }

    @Test
    void theErrorCodeTableCarriesOnlyTheCodesTheGatewayReturns() {
        List<String> codes = WalletValues.CustomerSessionErrorCode.ALL;
        for (String removed : List.of("AUTH_PASSWORD_POLICY_VIOLATION", "AUTH_PASSWORD_SETUP_REQUIRED",
                "AUTH_PASSWORD_REQUIRED", "AUTH_PASSWORD_NOT_ALLOWED")) {
            assertFalse(codes.contains(removed), removed);
            assertFalse(WalletValues.CUSTOMER_PASSWORD_POLICY_CODES.contains(removed), removed);
        }
        assertEquals("auth.permission.forbidden", WalletValues.CustomerSessionErrorCode.PERMISSION_FORBIDDEN);
        assertFalse(codes.contains("WALLET_INSUFFICIENT_SCOPE"));
        for (String code : List.of("AUTH_CREDENTIAL_BINDING_MISMATCH", "AUTH_INTERNAL_ERROR",
                "WALLET_CUSTOMER_REVOKE_INCOMPLETE", "WALLET_STORE_NAME_UNAVAILABLE",
                "AUTH_MERCHANT_SESSION_RATE_LIMITED", "AUTH_CUSTOMER_PASSWORD_REQUIRED",
                "AUTH_MERCHANT_SESSION_PASSWORD_NOT_EXPECTED", "AUTH_UPSTREAM_ERROR")) {
            assertTrue(codes.contains(code), code);
        }
        assertEquals(codes.size(), new TreeSet<>(codes).size(), "no code twice");
        assertTrue(WalletValues.CUSTOMER_PASSWORD_POLICY_CODES.stream().allMatch(c -> c.startsWith(
                "AUTH_CUSTOMER_PASSWORD_")));
    }

    @Test
    void a401OnACustomerSessionRouteIsNotAnsweredByReSending() {
        Gateway gateway = new Gateway(call -> error(401, "AUTH_INVALID_CREDENTIALS"));
        LunixiApiException error = assertThrows(LunixiApiException.class,
                () -> wallet(gateway).customerSessions().start(with(start(), "password", "wrong-pass"), "start-1"));
        assertEquals(Optional.of("AUTH_INVALID_CREDENTIALS"), error.code());
        assertEquals(1, gateway.calls.size());
        assertEquals(1, gateway.tokenCalls.size(), "no second merchant token is minted");
    }

    @Test
    void refreshErrorsAreTypedAndARefreshIsSentOnce() {
        Gateway reused = new Gateway(call -> error(401, "AUTH_REFRESH_REUSED"));
        WalletCustomerRefreshReusedException reuse = assertThrows(WalletCustomerRefreshReusedException.class,
                () -> wallet(reused).customerSessions().refresh("at_custr_refresh_1"));
        assertTrue(reuse.sessionEnded());
        assertEquals(1, reused.calls.size(), "a refresh token is never sent twice");

        Gateway binding = new Gateway(call -> error(401, "AUTH_SESSION_BINDING_MISMATCH"));
        WalletCustomerSessionBindingException bound = assertThrows(WalletCustomerSessionBindingException.class,
                () -> wallet(binding).customerSessions().refresh("at_custr_refresh_1"));
        assertFalse(bound.sessionEnded());

        Gateway network = new Gateway(call -> {
            throw new LunixiApiException("socket hang up", new java.io.IOException("reset"));
        });
        assertThrows(LunixiApiException.class, () -> wallet(network).customerSessions().refresh("at_custr_refresh_1"));
        assertEquals(1, network.calls.size(), "no retry: the gateway may have rotated it");

        Gateway server = new Gateway(call -> error(500, "AUTH_INTERNAL_ERROR"));
        assertThrows(LunixiApiException.class, () -> wallet(server).customerSessions().complete(
                with(target(), "challengeId", CHALLENGE, "code", "123456"), "complete-1", null));
        assertEquals(1, server.calls.size(), "complete is not retried after a 5xx");
    }

    // ── Portal: Bearer + signature ───────────────────────────────────────────

    @Test
    void portalCallsCarryTheCustomerBearerAndTheSignatureOfTheSameKey() throws Exception {
        Gateway gateway = new Gateway(call -> ok());
        WalletPortalClient portal = wallet(gateway).portal(CUSTOMER_KEY, new InMemoryWalletCustomerTokenStore());
        portal.saveSession(issued(1));
        portal.getMe();
        portal.quoteW2W(map("sourceWalletAccountId", ACCOUNT, "destinationWalletNo", "5810763412", "amount", "12550",
                "currency", "TRY"));
        portal.getLoyaltyBalance(LOYALTY, 10);
        List<Call> calls = gateway.snapshot();
        for (Call call : calls) {
            assertEquals("Bearer at_cust_access_1", call.headers().get("Authorization"));
            assertVerifies(call);
        }
        assertEquals("/api/portal/v1/wallet/me", calls.get(0).path());
        assertNotNull(calls.get(1).headers().get(CanonicalRequest.HEADER_DIGEST), "the body is digested and signed");
        assertEquals("/api/portal/v1/wallet/me/loyalty/balance?loyaltyProgramId=" + LOYALTY + "&lotLimit=10",
                calls.get(2).target());
        assertTrue(gateway.tokenCalls.isEmpty(), "no merchant access token is minted for portal calls");
    }

    static Map<String, Consumer<WalletPortalClient>> portalInvocations() {
        Map<String, Consumer<WalletPortalClient>> out = new LinkedHashMap<>();
        out.put("getMe", WalletPortalClient::getMe);
        out.put("getBalances", WalletPortalClient::getBalances);
        out.put("listWallets", WalletPortalClient::listWallets);
        out.put("getLimits", p -> p.getLimits(map("operationType", "W2W", "currency", "TRY")));
        out.put("getKycLevel", WalletPortalClient::getKycLevel);
        out.put("listOperations", p -> p.listOperations(map("statuses", List.of("COMPLETED", "FAILED"), "limit", 20)));
        out.put("getOperation", p -> p.getOperation(OPERATION));
        out.put("getOperationReceipt", p -> p.getOperationReceipt(OPERATION));
        out.put("startCardTopup", p -> p.startCardTopup(map("creditWalletAccountId", ACCOUNT, "amount", "25000",
                "currency", "TRY", "returnUrl", "https://shop.example/return"), "topup-1"));
        out.put("getTopup", p -> p.getTopup(OPERATION));
        out.put("quoteW2W", p -> p.quoteW2W(map("sourceWalletAccountId", ACCOUNT, "destinationWalletNo", "5810763412",
                "amount", "12550", "currency", "TRY")));
        out.put("initiateW2W", p -> p.initiateW2W(map("sourceWalletAccountId", ACCOUNT, "destinationWalletNo",
                "5810763412", "amount", "12550", "currency", "TRY", "locale", "tr"), "w2w-init-1"));
        out.put("completeW2W", p -> p.completeW2W(OPERATION, map("integrityHash", "a".repeat(64), "nonce",
                "b".repeat(32), "trustedActionToken", "tat_1"), "w2w-complete-1"));
        out.put("startOperationStepUp", p -> p.startOperationStepUp(OPERATION, map("password", "wallet-pass-2026",
                "locale", "tr"), "stepup_req_0001"));
        out.put("verifyOperationStepUp", p -> p.verifyOperationStepUp(OPERATION, map("challengeId", CHALLENGE,
                "code", "123456")));
        out.put("priceQrPay", p -> p.priceQrPay(map("payload", "LNX1|MERCHANT_DYNAMIC|TRY|sig",
                "sourceWalletAccountId", ACCOUNT)));
        out.put("payQr", p -> p.payQr(map("payload", "LNX1|P2P_STATIC|TRY|sig", "sourceWalletAccountId", ACCOUNT,
                "amount", "7500"), "qr-pay-1"));
        out.put("completeQrPay", p -> p.completeQrPay(QR, map("operationId", OPERATION, "integrityHash",
                "a".repeat(64), "nonce", "b".repeat(32), "otpCode", "123456"), "qr-complete-1"));
        out.put("mintPaymentCode", p -> p.mintPaymentCode("TRY"));
        out.put("revokePaymentCode", WalletPortalClient::revokePaymentCode);
        out.put("listLoyaltyPrograms", WalletPortalClient::listLoyaltyPrograms);
        out.put("getLoyaltyBalance", p -> p.getLoyaltyBalance(LOYALTY));
        out.put("getLoyaltyHistory", p -> p.getLoyaltyHistory(LOYALTY, 50));
        out.put("redeemLoyaltyPoints", p -> p.redeemLoyaltyPoints(map("loyaltyProgramId", LOYALTY, "walletAccountId",
                ACCOUNT, "points", "500"), "redeem-key-0001"));
        out.put("getCashback", p -> p.getCashback(10));
        out.put("getTier", WalletPortalClient::getTier);
        out.put("startPhoneVerification", p -> p.startPhoneVerification(map("locale", "tr"), null));
        out.put("completePhoneVerification", p -> p.completePhoneVerification(map("challengeId", CHALLENGE, "code",
                "483920")));
        out.put("startEmailChange", p -> p.startEmailChange(map("newEmail", "new@example.com", "password",
                "wallet-pass-2026", "locale", "tr"), "email-change-key-0001"));
        out.put("getEmailChange", p -> p.getEmailChange(CHANGE));
        out.put("resendEmailChange", p -> p.resendEmailChange(CHANGE, map("locale", "tr")));
        out.put("verifyCurrentEmailChange", p -> p.verifyCurrentEmailChange(CHANGE, map("code", "123456")));
        out.put("completeEmailChange", p -> p.completeEmailChange(CHANGE, map("code", "654321", "locale", "tr")));
        return out;
    }

    @Test
    void everyPortalRouteIsReachableSignedAndKeyedAsItsRouteSays() throws Exception {
        Gateway gateway = new Gateway(call -> ok());
        WalletPortalClient portal = wallet(gateway).portal(CUSTOMER_KEY, new InMemoryWalletCustomerTokenStore());
        portal.saveSession(issued(1));
        Map<String, Consumer<WalletPortalClient>> invocations = portalInvocations();
        assertEquals(new TreeSet<>(WalletPortalRoutes.ROUTES.keySet()), new TreeSet<>(invocations.keySet()));
        for (Map.Entry<String, Consumer<WalletPortalClient>> entry : invocations.entrySet()) {
            String name = entry.getKey();
            int before = gateway.calls.size();
            entry.getValue().accept(portal);
            assertEquals(before + 1, gateway.calls.size(), name);
            Call call = gateway.snapshot().get(before);
            Route route = WalletPortalRoutes.route(name);
            assertEquals(route.method(), call.method(), name);
            assertTrue(call.path().matches("^" + route.path().replaceAll(":[A-Za-z]+", "[^/]+") + "$"), name);
            assertEquals(route.idempotencyKey(), call.headers().get("Idempotency-Key") != null, name);
            assertEquals("Bearer at_cust_access_1", call.headers().get("Authorization"), name);
            assertVerifies(call);
            if (call.body() != null) {
                for (String key : Json.parseObject(call.body()).keySet()) {
                    assertTrue(route.bodyFields().contains(key), name + ": " + key);
                }
            }
        }
        Call list = gateway.snapshot().stream().filter(c -> c.path().endsWith("/me/operations")).findFirst()
                .orElseThrow();
        assertEquals("COMPLETED,FAILED", list.query().get("statuses"));
        Call redeem = gateway.snapshot().stream().filter(c -> c.path().endsWith("/me/loyalty/redeem")).findFirst()
                .orElseThrow();
        assertEquals("redeem-key-0001", Json.parseObject(redeem.body()).get("idempotencyKey"));
        assertNull(redeem.headers().get("Idempotency-Key"), "the redeem key travels in the body");
    }

    @Test
    void priceQrPayIsUnkeyedAndPayQrCarriesTheQuote() throws Exception {
        Gateway gateway = new Gateway(call -> ok());
        WalletPortalClient portal = wallet(gateway).portal(CUSTOMER_KEY, new InMemoryWalletCustomerTokenStore());
        portal.saveSession(issued(1));
        assertRefused(() -> portal.priceQrPay(map("payload", "LNX1|MERCHANT_DYNAMIC|TRY|sig",
                "sourceWalletAccountId", "not-a-uuid")), "sourceWalletAccountId has an invalid format");
        assertRefused(() -> portal.payQr(map("payload", "LNX1|MERCHANT_DYNAMIC|TRY|sig", "sourceWalletAccountId",
                ACCOUNT, "priceQuoteId", "q".repeat(129)), "qr-pay-1"), "priceQuoteId must be at most 128");
        portal.priceQrPay(map("payload", "LNX1|MERCHANT_DYNAMIC|TRY|sig", "sourceWalletAccountId", ACCOUNT));
        portal.payQr(map("payload", "LNX1|MERCHANT_DYNAMIC|TRY|sig", "sourceWalletAccountId", ACCOUNT,
                "priceQuoteId", "q-1"), "qr-pay-1");
        List<Call> calls = gateway.snapshot();
        assertEquals(2, calls.size());
        assertEquals("POST", calls.get(0).method());
        assertEquals("/api/portal/v1/wallet/me/qr/pay/price", calls.get(0).path());
        assertNull(calls.get(0).headers().get("Idempotency-Key"), "pricing takes no key");
        assertEquals(map("payload", "LNX1|MERCHANT_DYNAMIC|TRY|sig", "sourceWalletAccountId", ACCOUNT),
                Json.parseObject(calls.get(0).body()));
        assertEquals("/api/portal/v1/wallet/me/qr/pay", calls.get(1).path());
        assertEquals("qr-pay-1", calls.get(1).headers().get("Idempotency-Key"));
        assertEquals("q-1", Json.parseObject(calls.get(1).body()).get("priceQuoteId"));
    }

    @Test
    void phoneVerificationSendsTheOptionalKeyOnlyWhenGivenAndSignsAnEmptyBody() throws Exception {
        Gateway gateway = new Gateway(call -> ok());
        WalletPortalClient portal = wallet(gateway).portal(CUSTOMER_KEY, new InMemoryWalletCustomerTokenStore());
        portal.saveSession(issued(1));
        portal.startPhoneVerification(null, "phone-verify-key-0001");
        portal.startPhoneVerification(Map.of(), null);
        List<Call> calls = gateway.snapshot();
        assertEquals("/api/portal/v1/wallet/me/phone-verification/start", calls.get(0).path());
        assertEquals("phone-verify-key-0001", calls.get(0).headers().get("Idempotency-Key"));
        assertNull(calls.get(1).headers().get("Idempotency-Key"));
        for (Call call : calls) {
            assertEquals("{}", call.body());
            assertVerifies(call);
        }
    }

    @Test
    void portalCallsAreCheckedBeforeAnythingIsSent() {
        Gateway gateway = new Gateway(call -> ok());
        WalletPortalClient p = wallet(gateway).portal(CUSTOMER_KEY, new InMemoryWalletCustomerTokenStore());
        p.saveSession(issued(1));
        assertRefused(() -> p.startOperationStepUp(OPERATION, map("password", "p"), "short"), "invalid format");
        assertRefused(() -> p.startOperationStepUp(OPERATION, map("password", "p"), "has space 123"), "invalid format");
        assertRefused(() -> p.startOperationStepUp(OPERATION, map("password", "p"), null),
                "Idempotency-Key is required");
        assertRefused(() -> p.verifyOperationStepUp(OPERATION, map("challengeId", CHALLENGE, "code", "1234")),
                "code has an invalid format");
        assertRefused(() -> p.initiateW2W(map("sourceWalletAccountId", ACCOUNT, "amount", "100", "currency", "TRY",
                "otpChannel", "SMS"), "k1"), "does not accept otpChannel");
        assertRefused(() -> p.quoteW2W(map("sourceWalletAccountId", ACCOUNT, "amount", 125.5, "currency", "TRY")),
                "minor units");
        assertRefused(() -> p.quoteW2W(map("sourceWalletAccountId", ACCOUNT, "amount", "100", "currency", "TRY",
                "destinationWalletNo", "123")), "destinationWalletNo has an invalid format");
        assertRefused(() -> p.initiateW2W(map("sourceWalletAccountId", ACCOUNT, "amount", "100", "currency", "TRY"),
                null), "Idempotency-Key is required");
        assertRefused(() -> p.getLoyaltyBalance(null), "requires loyaltyProgramId");
        assertRefused(() -> p.getLoyaltyHistory(LOYALTY, 201), "limit must be an integer");
        assertRefused(() -> p.listOperations(map("endUserId", "x")), "does not accept the filter");
        assertRefused(() -> p.listOperations(map("statuses", List.of("completed"))), "statuses has an invalid value");
        assertRefused(() -> p.redeemLoyaltyPoints(map("loyaltyProgramId", LOYALTY, "walletAccountId", ACCOUNT,
                "points", "5"), "short"), "idempotencyKey must be at least 8");
        assertRefused(() -> p.startPhoneVerification(Map.of(), "too-short-key"), "invalid format");
        assertRefused(() -> p.startPhoneVerification(map("locale", "Turkish"), null), "locale has an invalid format");
        assertRefused(() -> p.startPhoneVerification(map("locale", "tr", "channel", "EMAIL"), null),
                "does not accept channel");
        assertRefused(() -> p.completePhoneVerification(map("challengeId", CHALLENGE, "code", "12")),
                "code has an invalid format");
        assertRefused(() -> p.startCardTopup(map("creditWalletAccountId", ACCOUNT, "amount", "100", "currency", "TRY",
                "buyer", "x"), "t-1"), "buyer must be an object");
        assertRefused(() -> p.startEmailChange(map("newEmail", "new@example.com", "password", "p"), null),
                "Idempotency-Key is required");
        assertRefused(() -> p.startEmailChange(map("newEmail", "new@example.com", "password", "p"), "short-key"),
                "invalid format");
        assertRefused(() -> p.startEmailChange(map("newEmail", "not-an-address", "password", "p"),
                "email-change-key-0001"), "newEmail has an invalid format");
        assertRefused(() -> p.startEmailChange(map("newEmail", "a".repeat(150) + "@example.com", "password", "p"),
                "email-change-key-0001"), "newEmail must be at most 160");
        assertRefused(() -> p.startEmailChange(map("newEmail", "new@example.com"), "email-change-key-0001"),
                "requires password");
        assertRefused(() -> p.startEmailChange(map("newEmail", "new@example.com", "password", "p", "channel",
                "EMAIL"), "email-change-key-0001"), "does not accept channel");
        assertRefused(() -> p.verifyCurrentEmailChange(CHANGE, map("code", "12345")), "code has an invalid format");
        assertRefused(() -> p.completeEmailChange(CHANGE, map("code", "1234567890a")), "code has an invalid format");
        assertRefused(() -> p.resendEmailChange(CHANGE, map("locale", "tr", "newEmail", "x@example.com")),
                "does not accept newEmail");
        assertRefused(() -> p.getEmailChange(""), "changeId is required");
        assertTrue(gateway.calls.isEmpty());
    }

    @Test
    void emailChangeRoutesKeyAndBodyAndCompletionForgetsTheSession() throws Exception {
        Gateway gateway = new Gateway(call -> call.path().endsWith("/complete")
                ? ok(map("changeId", CHANGE, "phase", "COMPLETED", "reauthRequired", true))
                : ok(map("changeId", CHANGE, "phase", "CURRENT", "reauthRequired", false)));
        InMemoryWalletCustomerTokenStore store = new InMemoryWalletCustomerTokenStore();
        WalletPortalClient portal = wallet(gateway).portal(CUSTOMER_KEY, store);
        portal.saveSession(issued(1));
        portal.startEmailChange(map("newEmail", "new@example.com", "password", "wallet-pass-2026"),
                "email-change-key-0001");
        portal.resendEmailChange(CHANGE, null);
        portal.verifyCurrentEmailChange(CHANGE, map("code", "123456"));
        assertTrue(portal.hasSession());
        Map<String, Object> done = portal.completeEmailChange(CHANGE, map("code", "654321"));
        assertEquals(Boolean.TRUE, done.get("reauthRequired"));
        List<Call> calls = gateway.snapshot();
        String base = "/api/portal/v1/wallet/auth/email-change";
        assertEquals(List.of(base, base + "/" + CHANGE + "/resend", base + "/" + CHANGE + "/current",
                base + "/" + CHANGE + "/complete"), calls.stream().map(Call::path).toList());
        assertEquals("email-change-key-0001", calls.get(0).headers().get("Idempotency-Key"));
        assertEquals(map("newEmail", "new@example.com", "password", "wallet-pass-2026"),
                new LinkedHashMap<>(Json.parseObject(calls.get(0).body())));
        assertEquals("{}", calls.get(1).body());
        for (Call call : calls.subList(1, calls.size())) {
            assertNull(call.headers().get("Idempotency-Key"), call.path());
        }
        for (Call call : calls) {
            assertEquals("Bearer at_cust_access_1", call.headers().get("Authorization"));
            assertVerifies(call);
        }
        assertTrue(store.get(CUSTOMER_KEY).isEmpty(), "the platform ended the sessions: the stored tokens are deleted");
        assertFalse(portal.hasSession());
    }

    @Test
    void anEmailChangeCompletionWithoutReauthKeepsTheSession() {
        Gateway gateway = new Gateway(call -> ok(map("changeId", CHANGE, "phase", "NEW", "reauthRequired", false)));
        WalletPortalClient portal = wallet(gateway).portal(CUSTOMER_KEY, new InMemoryWalletCustomerTokenStore());
        portal.saveSession(issued(1));
        portal.completeEmailChange(CHANGE, map("code", "654321"));
        assertTrue(portal.hasSession());
    }

    @Test
    void portalEndUserIpIsCheckedOnceAndSentOnEveryPortalCall() throws Exception {
        Gateway gateway = new Gateway(call -> ok());
        WalletClient wallet = wallet(gateway);
        InMemoryWalletCustomerTokenStore store = new InMemoryWalletCustomerTokenStore();
        for (String bad : List.of("not-an-ip", "300.1.1.1", "", "example.com")) {
            assertRefused(() -> wallet.portal(CUSTOMER_KEY, store, 30, bad), "endUserIp must be an IPv4 or IPv6");
        }
        WalletPortalClient portal = wallet.portal(CUSTOMER_KEY, store, 30, " 203.0.113.7 ");
        assertEquals("203.0.113.7", portal.endUserIp());
        portal.saveSession(issued(1));
        portal.getMe();
        portal.startEmailChange(map("newEmail", "new@example.com", "password", "wallet-pass-2026"),
                "email-change-key-0001");
        WalletPortalClient v6 = wallet.portal(CUSTOMER_KEY, store).withEndUserIp("2001:db8::1");
        assertEquals("2001:db8::1", v6.endUserIp());
        v6.getBalances();
        WalletPortalClient without = v6.withEndUserIp(null);
        assertNull(without.endUserIp());
        without.getTier();
        List<Call> calls = gateway.snapshot();
        assertEquals("203.0.113.7", calls.get(0).headers().get("X-Lunixi-End-User-Ip"));
        assertEquals("203.0.113.7", calls.get(1).headers().get("X-Lunixi-End-User-Ip"));
        assertEquals("2001:db8::1", calls.get(2).headers().get("X-Lunixi-End-User-Ip"));
        assertNull(calls.get(3).headers().get("X-Lunixi-End-User-Ip"));
        for (Call call : calls) {
            assertVerifies(call);
        }
    }

    // ── Token store contract ─────────────────────────────────────────────────

    @Test
    void tokenStoreContractRecordsMissingSessionsAndMalformedRecords() {
        Gateway gateway = new Gateway(call -> ok());
        WalletClient wallet = wallet(gateway);
        InMemoryWalletCustomerTokenStore store = new InMemoryWalletCustomerTokenStore();
        assertThrows(ConfigurationException.class, () -> wallet.portal("", store));
        assertThrows(ConfigurationException.class, () -> wallet.portal(CUSTOMER_KEY, null));
        assertThrows(ConfigurationException.class, () -> wallet.portal(CUSTOMER_KEY, store, -1));
        WalletPortalClient portal = wallet.portal(CUSTOMER_KEY, store);

        assertFalse(portal.hasSession());
        WalletCustomerSessionExpiredException missing = assertThrows(WalletCustomerSessionExpiredException.class,
                portal::getMe);
        assertEquals(0, missing.statusCode());
        assertTrue(missing.sessionEnded());
        assertEquals(CUSTOMER_KEY, missing.customerKey());
        assertTrue(gateway.calls.isEmpty(), "nothing is sent without a session");

        long before = now();
        Map<String, Object> saved = portal.saveSession(issued(1));
        assertEquals("cs_session_1", saved.get("sessionId"));
        WalletCustomerSessionRecord record = store.get(CUSTOMER_KEY).orElseThrow();
        assertTrue(record.expiresAt() >= before + 900 && record.expiresAt() <= now() + 900);
        assertFalse(record.toString().contains("at_cust"), "toString never prints the tokens");
        assertTrue(portal.hasSession());

        assertThrows(LunixiApiException.class, () -> portal.saveSession(map("accessToken", "at_live_x",
                "refreshToken", "at_custr_1", "expiresIn", 900L, "refreshExpiresAt", 1L)));
        assertThrows(LunixiApiException.class, () -> portal.saveSession(with(issued(2), "expiresIn", 0L)));

        portal.forgetSession();
        assertTrue(store.get(CUSTOMER_KEY).isEmpty());

        WalletCustomerTokenStore broken = new WalletCustomerTokenStore() {
            @Override
            public Optional<WalletCustomerSessionRecord> get(String customerKey) {
                return Optional.of(new WalletCustomerSessionRecord(null, null, null, 0, 0));
            }

            @Override
            public void set(String customerKey, WalletCustomerSessionRecord value) {
            }

            @Override
            public void delete(String customerKey) {
            }
        };
        assertThrows(ConfigurationException.class, () -> wallet.portal(CUSTOMER_KEY, broken).getMe());
    }

    // ── Refresh: single flight, reuse, other processes ───────────────────────

    @Test
    void anExpiringAccessTokenIsRefreshedOnceForManyConcurrentCalls() throws Exception {
        int[] rotation = {1};
        Gateway gateway = new Gateway(call -> {
            if (call.isRefresh()) {
                sleepQuietly(50);
                synchronized (rotation) {
                    rotation[0]++;
                    return ok(issued(rotation[0]));
                }
            }
            return ok(Map.of("ok", true));
        });
        InMemoryWalletCustomerTokenStore store = new InMemoryWalletCustomerTokenStore();
        store.set(CUSTOMER_KEY, stored(1, now() + 5));
        WalletClient wallet = wallet(gateway);
        WalletPortalClient first = wallet.portal(CUSTOMER_KEY, store);
        WalletPortalClient second = wallet.portal(CUSTOMER_KEY, store);
        List<Runnable> work = List.of(first::getMe, first::getBalances, first::getTier, second::getMe,
                second::listWallets);
        CyclicBarrier barrier = new CyclicBarrier(work.size());
        List<Throwable> failures = Collections.synchronizedList(new ArrayList<>());
        List<Thread> threads = new ArrayList<>();
        for (Runnable task : work) {
            Thread thread = new Thread(() -> {
                try {
                    barrier.await(5, TimeUnit.SECONDS);
                    task.run();
                } catch (Throwable failure) {
                    failures.add(failure);
                }
            });
            threads.add(thread);
            thread.start();
        }
        for (Thread thread : threads) {
            thread.join(10_000);
        }
        assertEquals(List.of(), failures);
        List<Call> refreshes = gateway.snapshot().stream().filter(Call::isRefresh).toList();
        assertEquals(1, refreshes.size(), "one refresh per customer, shared by every portal client");
        assertEquals(Map.of("refreshToken", "at_custr_refresh_1"), Json.parseObject(refreshes.get(0).body()));
        assertEquals("Bearer " + MERCHANT_TOKEN, refreshes.get(0).headers().get("Authorization"),
                "the refresh is a signed merchant call");
        for (Call call : gateway.snapshot()) {
            if (!call.isRefresh()) {
                assertEquals("at_cust_access_2", call.bearer());
            }
        }
        assertEquals("at_custr_refresh_2", store.get(CUSTOMER_KEY).orElseThrow().refreshToken());
    }

    @Test
    void a401CustomerSessionInvalidRefreshesOnceAndReSends() {
        int[] rotation = {1};
        Gateway gateway = new Gateway(call -> {
            if (call.isRefresh()) {
                rotation[0]++;
                return ok(issued(rotation[0]));
            }
            return "at_cust_access_1".equals(call.bearer()) ? error(401, "AUTH_CUSTOMER_SESSION_INVALID")
                    : ok(Map.of("id", "me"));
        });
        InMemoryWalletCustomerTokenStore store = new InMemoryWalletCustomerTokenStore();
        store.set(CUSTOMER_KEY, stored(1));
        assertEquals(Map.of("id", "me"), wallet(gateway).portal(CUSTOMER_KEY, store).getMe());
        assertEquals(List.of("at_cust_access_1", "refresh", "at_cust_access_2"), gateway.snapshot().stream()
                .map(c -> c.isRefresh() ? "refresh" : c.bearer()).toList());
    }

    @Test
    void aTokenStillRefusedAfterARefreshEndsTheSession() {
        Gateway gateway = new Gateway(call -> call.isRefresh() ? ok(issued(2))
                : error(401, "AUTH_CUSTOMER_SESSION_INVALID"));
        InMemoryWalletCustomerTokenStore store = new InMemoryWalletCustomerTokenStore();
        store.set(CUSTOMER_KEY, stored(1));
        WalletCustomerSessionExpiredException ended = assertThrows(WalletCustomerSessionExpiredException.class,
                () -> wallet(gateway).portal(CUSTOMER_KEY, store).getMe());
        assertTrue(ended.sessionEnded());
        assertEquals(1, gateway.snapshot().stream().filter(Call::isRefresh).count());
        assertTrue(store.get(CUSTOMER_KEY).isEmpty());
    }

    @Test
    void refreshReuseDeletesTheRecordAndABindingErrorKeepsIt() {
        Gateway reused = new Gateway(call -> call.isRefresh() ? error(401, "AUTH_REFRESH_REUSED") : ok());
        InMemoryWalletCustomerTokenStore store = new InMemoryWalletCustomerTokenStore();
        store.set(CUSTOMER_KEY, stored(1, now() - 1));
        WalletCustomerRefreshReusedException reuse = assertThrows(WalletCustomerRefreshReusedException.class,
                () -> wallet(reused).portal(CUSTOMER_KEY, store).getMe());
        assertEquals(CUSTOMER_KEY, reuse.customerKey());
        assertTrue(store.get(CUSTOMER_KEY).isEmpty());
        assertEquals(1, reused.calls.size(), "only the refresh was sent");

        Gateway binding = new Gateway(call -> error(401, "AUTH_SESSION_BINDING_MISMATCH"));
        InMemoryWalletCustomerTokenStore kept = new InMemoryWalletCustomerTokenStore();
        kept.set(CUSTOMER_KEY, stored(1));
        WalletCustomerSessionBindingException bound = assertThrows(WalletCustomerSessionBindingException.class,
                () -> wallet(binding).portal(CUSTOMER_KEY, kept).getMe());
        assertFalse(bound.sessionEnded());
        assertEquals("at_cust_access_1", kept.get(CUSTOMER_KEY).orElseThrow().accessToken());
    }

    @Test
    void anExpiredRefreshTokenIsNotSentAndTheRecordIsDeleted() {
        Gateway gateway = new Gateway(call -> ok());
        InMemoryWalletCustomerTokenStore store = new InMemoryWalletCustomerTokenStore();
        store.set(CUSTOMER_KEY, new WalletCustomerSessionRecord("at_cust_access_1", "at_custr_refresh_1",
                "cs_session_1", now() - 10, now() - 1));
        assertThrows(WalletCustomerSessionExpiredException.class,
                () -> wallet(gateway).portal(CUSTOMER_KEY, store).getMe());
        assertTrue(gateway.calls.isEmpty());
        assertTrue(store.get(CUSTOMER_KEY).isEmpty());
    }

    @Test
    void aRefreshMadeByAnotherProcessIsPickedUp() {
        List<String> sent = new ArrayList<>();
        WalletCustomerTokens tokens = new WalletCustomerTokens(token -> {
            sent.add(token);
            return issued(9);
        });
        InMemoryWalletCustomerTokenStore store = new InMemoryWalletCustomerTokenStore();
        store.set(CUSTOMER_KEY, stored(2));
        // The caller still holds token 1 (it read the store before the other process refreshed).
        assertEquals("at_cust_access_2", tokens.refresh(CUSTOMER_KEY, store, "at_cust_access_1").accessToken());
        assertEquals(List.of(), sent);
    }

    @Test
    void refreshInProgressWaitsAndNeverReSendsTheRefreshToken() {
        List<String> sent = new ArrayList<>();
        InMemoryWalletCustomerTokenStore store = new InMemoryWalletCustomerTokenStore();
        store.set(CUSTOMER_KEY, stored(1, now() - 1));
        Function<String, Map<String, Object>> inProgress = token -> {
            sent.add(token);
            throw new LunixiApiException("in progress", 409, "AUTH_REFRESH_IN_PROGRESS", Map.of(), null);
        };
        List<Long> waits = new ArrayList<>();
        WalletCustomerTokens tokens = new WalletCustomerTokens(inProgress, wait -> {
            waits.add(wait);
            if (waits.size() == 2) {
                store.set(CUSTOMER_KEY, stored(2)); // the other process stored its rotation
            }
        }, WalletCustomerSessionTest::now);
        assertEquals("at_cust_access_2", tokens.refresh(CUSTOMER_KEY, store, "at_cust_access_1").accessToken());
        assertEquals(List.of("at_custr_refresh_1"), sent, "sent once");
        assertEquals(List.of(250L, 500L), waits);

        List<Long> stuckWaits = new ArrayList<>();
        WalletCustomerTokens stuck = new WalletCustomerTokens(inProgress, stuckWaits::add,
                WalletCustomerSessionTest::now);
        store.set(CUSTOMER_KEY, stored(3, now() - 1));
        WalletCustomerSessionException pending = assertThrows(WalletCustomerSessionException.class,
                () -> stuck.refresh(CUSTOMER_KEY, store, "at_cust_access_3"));
        assertEquals(Optional.of("AUTH_REFRESH_IN_PROGRESS"), pending.code());
        assertFalse(pending.sessionEnded());
        assertEquals(CUSTOMER_KEY, pending.customerKey());
        assertEquals(WalletCustomerTokens.REFRESH_IN_PROGRESS_WAITS_MS, stuckWaits);
        assertEquals("at_custr_refresh_3", store.get(CUSTOMER_KEY).orElseThrow().refreshToken(), "the record is kept");
    }

    @Test
    void aStoreWithALockRunsEachRefreshInsideTheLock() throws Exception {
        List<String> locks = Collections.synchronizedList(new ArrayList<>());
        InMemoryWalletCustomerTokenStore memory = new InMemoryWalletCustomerTokenStore();
        WalletCustomerTokenStore store = new WalletCustomerTokenStore() {
            @Override
            public Optional<WalletCustomerSessionRecord> get(String customerKey) {
                return memory.get(customerKey);
            }

            @Override
            public void set(String customerKey, WalletCustomerSessionRecord record) {
                memory.set(customerKey, record);
            }

            @Override
            public void delete(String customerKey) {
                memory.delete(customerKey);
            }

            @Override
            public <T> T withLock(String customerKey, Supplier<T> work) {
                locks.add(customerKey);
                return work.get();
            }
        };
        store.set(CUSTOMER_KEY, stored(1, now() - 1));
        List<String> sent = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        WalletCustomerTokens tokens = new WalletCustomerTokens(token -> {
            sent.add(token);
            started.countDown();
            try {
                release.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
            return issued(2);
        });
        List<String> results = Collections.synchronizedList(new ArrayList<>());
        Runnable refresh = () -> results.add(tokens.refresh(CUSTOMER_KEY, store, "at_cust_access_1").accessToken());
        Thread leader = new Thread(refresh);
        leader.start();
        assertTrue(started.await(5, TimeUnit.SECONDS));
        List<Thread> followers = List.of(new Thread(refresh), new Thread(refresh));
        followers.forEach(Thread::start);
        Thread.sleep(200);
        release.countDown();
        leader.join(5_000);
        for (Thread follower : followers) {
            follower.join(5_000);
        }
        assertEquals(List.of("at_cust_access_2", "at_cust_access_2", "at_cust_access_2"), results);
        assertEquals(List.of(CUSTOMER_KEY), locks);
        assertEquals(List.of("at_custr_refresh_1"), sent);
    }

    @Test
    void typedErrorsKeepTheirPlaceInTheHierarchy() {
        assertInstanceOf(LunixiApiException.class, new WalletCustomerUpstreamException("m", 502,
                "AUTH_UPSTREAM_ERROR", Map.of(), null, false, null));
        assertInstanceOf(com.lunixi.sdk.exception.ServiceUnavailableException.class,
                new WalletCustomerSessionNotIssuedException("m", 503, Map.of(), null, null));
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
