package com.lunixi.sdk.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.lunixi.sdk.LunixiClient;
import com.lunixi.sdk.LunixiConfig;
import com.lunixi.sdk.auth.Ed25519KeyPair;
import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.exception.LunixiApiException;
import com.lunixi.sdk.http.RoutePage;
import com.lunixi.sdk.json.Json;
import com.lunixi.sdk.support.RecordingTransport;

/**
 * Agent sessions. Contract source: api-gateway {@code identity-agent.controller.ts} (the five session routes),
 * {@code identity-agent-mandate.controller.ts} ({@code GET :id/sessions}), {@code dtos/agent-session.dto.ts},
 * {@code dtos/verify-agent.dto.ts} ({@code sessionToken}), {@code dtos/query-agent-verification.dto.ts}
 * ({@code sessionId}); identity-service {@code interfaces/agent-session.interface.ts}. Every id, token and reference
 * here is made up.
 */
class IdentityAgentSessionTest {

    static final String GATEWAY = "https://gateway.invalid";
    static final String SESSIONS = GATEWAY + "/api/v1/identity/agents/sessions";
    static final String MANDATES = GATEWAY + "/api/v1/identity/agent-mandates";
    static final String MANDATE_ID = "3b2e8f4a-1c5d-4e7f-9a0b-c1d2e3f4a5b6";
    static final String SESSION_ID = "5d6e7f80-9a1b-4c2d-8e3f-405162738495";
    static final String TOKEN = "ags_" + "TESTtoken".repeat(4) + "TESTtok";

    static String view(String status) {
        return "{\"id\":\"" + SESSION_ID + "\",\"mandateId\":\"" + MANDATE_ID + "\",\"status\":\"" + status
                + "\",\"endReason\":" + ("ended".equals(status) ? "\"logout\"" : "null")
                + ",\"agent\":{\"issuerId\":\"agent.example\",\"keyId\":\"kid-test\"},"
                + "\"createdAt\":\"2026-12-08T10:00:00.000Z\",\"expiresAt\":\"2026-12-08T10:15:00.000Z\","
                + "\"idleExpiresAt\":null,\"lastSeenAt\":null,\"endedAt\":null,\"endedBy\":null,"
                + "\"verificationId\":\"agv_0123456789abcdef0123456789abcdef\",\"subjectErased\":false}";
    }

    RecordingTransport transport;
    IdentityClient identity;

    @BeforeEach
    void setUp() {
        transport = new RecordingTransport("/api/v1/auth/token", "fixture-only");
        identity = LunixiClient.create(LunixiConfig.builder().baseUrl(GATEWAY).keyId("test-key")
                .privateKey(Ed25519KeyPair.generate().privateKeyPem()).transport(transport).maxRetries(0).build())
                .identity();
    }

    static IdentityAgentHttpSignature signature() {
        return IdentityAgentHttpSignature.of("post", "shop.example.com", "/mcp")
                .signature("sig1=:ZmFrZS1zaWduYXR1cmU=:")
                .signatureInput("sig1=(\"@method\" \"@authority\" \"@path\");created=1765180800;nonce=\"n-test-1\"")
                .signatureAgent("\"https://agent.example\"");
    }

    static IdentityAgentSessionOpenRequest login() {
        return IdentityAgentSessionOpenRequest.create("mcp", MANDATE_ID, "customer-test-42", "login-test-0001")
                .httpSignature(signature());
    }

    static String refused(Runnable call) {
        return assertThrows(ConfigurationException.class, call::run).getMessage();
    }

    @Test
    void theSessionRoutesAndValuesAreOnTheTable() {
        assertTrue(TOKEN.matches("^ags_[A-Za-z0-9_-]{43}$"));
        Map<String, String[]> expected = Map.of(
                "openAgentSession", new String[] {"POST", "/api/v1/identity/agents/sessions"},
                "introspectAgentSession", new String[] {"POST", "/api/v1/identity/agents/sessions/introspect"},
                "refreshAgentSession", new String[] {"POST", "/api/v1/identity/agents/sessions/:sessionId/refresh"},
                "endAgentSession", new String[] {"POST", "/api/v1/identity/agents/sessions/:sessionId/end"},
                "listAgentMandateSessions", new String[] {"GET", "/api/v1/identity/agent-mandates/:mandateId/sessions"});
        expected.forEach((name, row) -> {
            assertEquals(row[0], IdentityRoutes.route(name).method(), name);
            assertEquals(row[1], IdentityRoutes.route(name).path(), name);
            assertFalse(IdentityRoutes.route(name).idempotencyKey(), name);
        });
        assertEquals(List.of("agentProof", "surface", "mandateId", "subjectRef", "idempotencyKey"),
                IdentityRoutes.route("openAgentSession").required());
        assertEquals(List.of("ttlSeconds", "idleTimeoutSeconds", "context"),
                IdentityRoutes.route("openAgentSession").optional());
        assertEquals(List.of("sessionToken"), IdentityRoutes.route("introspectAgentSession").required());
        assertEquals(List.of("ttlSeconds"), IdentityRoutes.route("refreshAgentSession").optional());
        assertEquals(List.of("endReason"), IdentityRoutes.route("endAgentSession").optional());
        assertTrue(IdentityRoutes.route("verifyAgent").optional().contains("sessionToken"));
        assertTrue(IdentityRoutes.route("listAgentVerifications").query().contains("sessionId"));
        assertEquals("sessionToken", IdentityRoutes.AGENT_VERIFY_FIELDS.get(13));
        assertEquals(List.of("agentProof", "surface", "mandateId", "subjectRef", "idempotencyKey", "ttlSeconds",
                "idleTimeoutSeconds", "context"), IdentityRoutes.AGENT_SESSION_OPEN_FIELDS);
        assertEquals(List.of("sessionToken", "agentProof"), IdentityRoutes.AGENT_SESSION_INTROSPECT_FIELDS);
        assertEquals(List.of("toolName"), IdentityRoutes.AGENT_SESSION_OPEN_CONTEXT_FIELDS);
        List<String> errors = IdentityAgentValues.ErrorCode.ALL;
        assertEquals(List.of("identity.agent_session.invalid_input", "identity.agent_session.invalid_payload",
                "identity.agent_session.invalid_token", "identity.agent_session.not_found",
                "identity.agent_session.unavailable", "identity.agent_session.invalid_cursor",
                "identity.agent_session.invalid_status_filter"), errors.subList(29, 36));
        assertEquals(List.of("idempotencyKey", "ttlSeconds"), IdentityRoutes.AGENT_SESSION_REFRESH_FIELDS);
        assertEquals(List.of("endReason"), IdentityRoutes.AGENT_SESSION_END_FIELDS);
        assertEquals(List.of("active", "ended", "expired"), IdentityAgentValues.SESSION_STATUSES);
        assertEquals(List.of("active", "ended", "expired", "not_found"), IdentityAgentValues.SESSION_LOOKUP_STATUSES);
        assertEquals(List.of("logout", "mandate_revoked", "subject_erased", "expired", "idle_timeout",
                "ended_by_merchant"), IdentityAgentValues.SESSION_END_REASONS);
        assertEquals(List.of("logout", "ended_by_merchant"), IdentityAgentValues.SESSION_REQUESTED_END_REASONS);
        assertEquals(List.of("matched", "issuer_mismatch", "key_mismatch", "proof_failed", "proof_missing"),
                IdentityAgentValues.SESSION_BINDINGS);
        List<String> skip = IdentityAgentValues.CONSUMPTION_SKIP_REASONS;
        assertEquals(List.of("session_not_active", "session_binding_mismatch", "session_limit",
                "catalog_version_unsupported"), skip.subList(5, 9));
        List<String> reasons = IdentityAgentValues.RECOMMENDATION_REASON_CODES;
        assertEquals(List.of("session_not_active", "session_binding_mismatch"), reasons.subList(5, 7));
        assertEquals(2, IdentityAgentValues.ACTION_CATALOG_VERSION);
        assertEquals("auth", IdentityAgentValues.ACTION_FAMILIES.get(13));
        assertEquals(List.of("auth.login", "auth.token_refresh", "auth.logout", "auth.signup", "auth.password_reset",
                "auth.session_list"), IdentityAgentValues.ACTIONS.subList(70, 76));
        assertEquals("access", IdentityAgentValues.ACTION_NATURES.get(4));
    }

    @Test
    @SuppressWarnings("unchecked")
    void openSessionSendsTheLoginAndReturnsTheTokenOnce() {
        transport.enqueue(200, "{\"success\":true,\"data\":{\"verificationId\":\"agv_0123456789abcdef0123456789abcdef\","
                + "\"replayed\":false,\"session\":{\"opened\":true,\"id\":\"" + SESSION_ID + "\",\"mandateId\":\""
                + MANDATE_ID + "\",\"token\":\"" + TOKEN + "\",\"tokenReturned\":true,"
                + "\"expiresAt\":\"2026-12-08T10:15:00.000Z\",\"idleExpiresAt\":\"2026-12-08T10:05:00.000Z\"}}}");
        transport.enqueue(200, "{\"success\":true,\"data\":{\"replayed\":true,\"session\":{\"opened\":true,\"id\":\""
                + SESSION_ID + "\",\"mandateId\":\"" + MANDATE_ID + "\",\"tokenReturned\":false,"
                + "\"expiresAt\":\"2026-12-08T10:15:00.000Z\",\"idleExpiresAt\":null}}}");
        transport.enqueue(200, "{\"success\":true,\"data\":{\"replayed\":false,"
                + "\"session\":{\"opened\":false,\"reason\":\"catalog_version_unsupported\"}}}");
        IdentityAgentSessionOpenRequest request = login().ttlSeconds(900).idleTimeoutSeconds(300).toolName("login");
        assertFalse(request.toString().contains("customer-test-42"));
        Map<String, Object> first = identity.agents().openSession(request);
        Map<String, Object> session = (Map<String, Object>) first.get("session");
        assertEquals(Boolean.TRUE, session.get("opened"));
        assertEquals(TOKEN, session.get("token"));
        Map<String, Object> replay = identity.agents().openSession(login());
        Map<String, Object> replayed = (Map<String, Object>) replay.get("session");
        assertEquals(Boolean.TRUE, replay.get("replayed"));
        assertEquals(Boolean.FALSE, replayed.get("tokenReturned"));
        assertNull(replayed.get("token"));
        Map<String, Object> refusedSession = (Map<String, Object>) identity.agents().openSession(login()).get("session");
        assertEquals(Boolean.FALSE, refusedSession.get("opened"));
        assertEquals("catalog_version_unsupported", refusedSession.get("reason"));

        RecordingTransport.Call call = transport.apiCalls().get(0);
        assertEquals("POST", call.method);
        assertEquals(SESSIONS, call.url);
        assertNull(call.headers.get("Idempotency-Key"));
        Map<String, Object> body = Json.parseObject(call.body);
        assertEquals(IdentityRoutes.AGENT_SESSION_OPEN_FIELDS, List.copyOf(body.keySet()));
        assertEquals("POST", ((Map<String, Object>) ((Map<String, Object>) body.get("agentProof"))
                .get("httpSignature")).get("method"));
        assertEquals(MANDATE_ID, body.get("mandateId"));
        assertEquals("customer-test-42", body.get("subjectRef"));
        assertEquals(900, ((Number) body.get("ttlSeconds")).intValue());
        assertEquals(300, ((Number) body.get("idleTimeoutSeconds")).intValue());
        assertEquals(Map.of("toolName", "login"), body.get("context"));
        Map<String, Object> minimal = Json.parseObject(transport.apiCalls().get(1).body);
        assertEquals(List.of("agentProof", "surface", "mandateId", "subjectRef", "idempotencyKey"),
                List.copyOf(minimal.keySet()));
    }

    @Test
    void openSessionRefusesBadInputNamingTheField() {
        IdentityAgentsClient agents = identity.agents();
        assertTrue(refused(() -> agents.openSession(IdentityAgentSessionOpenRequest.create("web", MANDATE_ID,
                "customer-test-42", "login-test-0001"))).contains("surface must be one of"));
        assertTrue(refused(() -> agents.openSession(IdentityAgentSessionOpenRequest.create("mcp", "42",
                "customer-test-42", "login-test-0001"))).contains("mandateId must be a UUID"));
        assertTrue(refused(() -> agents.openSession(IdentityAgentSessionOpenRequest.create("mcp", MANDATE_ID, null,
                "login-test-0001"))).contains("subjectRef is required"));
        String padded = refused(() -> agents.openSession(IdentityAgentSessionOpenRequest.create("mcp", MANDATE_ID,
                " customer-test-42", "login-test-0001")));
        assertTrue(padded.contains("subjectRef has an invalid format"));
        assertFalse(padded.contains("customer-test-42"));
        assertTrue(refused(() -> agents.openSession(IdentityAgentSessionOpenRequest.create("mcp", MANDATE_ID,
                "customer-test-42", "short"))).contains("idempotencyKey has an invalid format"));
        assertTrue(refused(() -> agents.openSession(login().ttlSeconds(59)))
                .contains("ttlSeconds must be an integer from 60 to 86400"));
        assertTrue(refused(() -> agents.openSession(login().ttlSeconds(86_401)))
                .contains("ttlSeconds must be an integer from 60 to 86400"));
        assertTrue(refused(() -> agents.openSession(login().idleTimeoutSeconds(3_601)))
                .contains("idleTimeoutSeconds must be an integer from 60 to 3600"));
        assertTrue(refused(() -> agents.openSession(login().toolName("log in")))
                .contains("context.toolName has an invalid format"));
        assertTrue(refused(() -> agents.openSession(null)).contains("agents.openSession request"));
        assertTrue(transport.apiCalls().isEmpty());
    }

    @Test
    @SuppressWarnings("unchecked")
    void introspectSessionSendsTheTokenInTheBodyOnly() {
        transport.enqueue(200, "{\"success\":true,\"data\":{\"session\":{\"status\":\"active\",\"id\":\"" + SESSION_ID
                + "\",\"mandateId\":\"" + MANDATE_ID + "\",\"expiresAt\":\"2026-12-08T10:15:00.000Z\","
                + "\"idleExpiresAt\":null,\"binding\":\"matched\"},\"checkedAt\":\"2026-12-08T10:01:00.000Z\"}}");
        transport.enqueue(200, "{\"success\":true,\"data\":{\"session\":{\"status\":\"not_found\"},"
                + "\"checkedAt\":\"2026-12-08T10:01:00.000Z\"}}");
        Map<String, Object> active = identity.agents().introspectSession(TOKEN, signature());
        assertEquals("matched", ((Map<String, Object>) active.get("session")).get("binding"));
        Map<String, Object> unknown = identity.agents().introspectSession(TOKEN);
        assertEquals("not_found", ((Map<String, Object>) unknown.get("session")).get("status"));

        RecordingTransport.Call call = transport.apiCalls().get(0);
        assertEquals(SESSIONS + "/introspect", call.url);
        assertFalse(call.url.contains("ags_"));
        Map<String, Object> body = Json.parseObject(call.body);
        assertEquals(List.of("sessionToken", "agentProof"), List.copyOf(body.keySet()));
        assertEquals(TOKEN, body.get("sessionToken"));
        assertEquals(List.of("sessionToken"), List.copyOf(Json.parseObject(transport.apiCalls().get(1).body).keySet()));

        IdentityAgentsClient agents = identity.agents();
        for (String bad : new String[] {"agt_" + TOKEN.substring(4), TOKEN.substring(0, 46), TOKEN + "A",
                TOKEN.substring(0, 46) + "="}) {
            String message = refused(() -> agents.introspectSession(bad));
            assertTrue(message.contains("sessionToken has an invalid format"), message);
            assertFalse(message.contains(bad));
        }
        assertTrue(refused(() -> agents.introspectSession(null)).contains("sessionToken is required"));
        assertEquals(2, transport.apiCalls().size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void refreshAndEndSession() {
        transport.enqueue(200, "{\"success\":true,\"data\":{\"refreshed\":true,\"replayed\":false,\"session\":"
                + view("active") + "}}");
        transport.enqueue(200, "{\"success\":true,\"data\":{\"refreshed\":false,\"replayed\":false,"
                + "\"reason\":\"session_not_active\",\"session\":" + view("expired") + "}}");
        transport.enqueue(200, "{\"success\":true,\"data\":{\"ended\":true,\"session\":" + view("ended") + "}}");
        transport.enqueue(200, "{\"success\":true,\"data\":{\"ended\":false,\"session\":" + view("ended") + "}}");
        IdentityAgentsClient agents = identity.agents();
        assertEquals(Boolean.TRUE, agents.refreshSession(SESSION_ID, "refresh-test-0001", 1800).get("refreshed"));
        Map<String, Object> notRefreshed = agents.refreshSession(SESSION_ID, "refresh-test-0002");
        assertEquals("session_not_active", notRefreshed.get("reason"));
        Map<String, Object> ended = agents.endSession(SESSION_ID, "ended_by_merchant");
        assertEquals("logout", ((Map<String, Object>) ended.get("session")).get("endReason"));
        assertEquals(Boolean.FALSE, agents.endSession(SESSION_ID).get("ended"));

        List<RecordingTransport.Call> calls = transport.apiCalls();
        assertEquals(SESSIONS + "/" + SESSION_ID + "/refresh", calls.get(0).url);
        assertEquals(SESSIONS + "/" + SESSION_ID + "/end", calls.get(2).url);
        assertEquals(Map.of("idempotencyKey", "refresh-test-0001", "ttlSeconds", 1800),
                normalized(Json.parseObject(calls.get(0).body)));
        assertEquals(Map.of("idempotencyKey", "refresh-test-0002"), Json.parseObject(calls.get(1).body));
        assertEquals(Map.of("endReason", "ended_by_merchant"), Json.parseObject(calls.get(2).body));
        assertEquals(Map.of(), Json.parseObject(calls.get(3).body));

        assertTrue(refused(() -> agents.refreshSession("42", "refresh-test-0003")).contains("sessionId must be a UUID"));
        assertTrue(refused(() -> agents.refreshSession(SESSION_ID, null)).contains("idempotencyKey is required"));
        assertTrue(refused(() -> agents.refreshSession(SESSION_ID, "refresh-test-0004", 30))
                .contains("ttlSeconds must be an integer from 60 to 86400"));
        assertTrue(refused(() -> agents.endSession("42")).contains("sessionId must be a UUID"));
        assertTrue(refused(() -> agents.endSession(SESSION_ID, "expired")).contains("endReason must be one of"));
        assertEquals(4, transport.apiCalls().size());

        transport.enqueue(404, "{\"success\":false,\"code\":\"identity.agent_session.not_found\","
                + "\"message\":\"Agent session not found.\"}");
        LunixiApiException error = assertThrows(LunixiApiException.class, () -> agents.endSession(SESSION_ID));
        assertEquals(404, error.statusCode());
        assertEquals(IdentityAgentValues.ErrorCode.SESSION_NOT_FOUND, error.code().orElse(null));
    }

    @Test
    void listSessionsOfAMandate() {
        transport.enqueue(200, "{\"success\":true,\"data\":[" + view("active") + "],"
                + "\"pageInfo\":{\"hasMore\":true,\"nextCursor\":\"cur_test_9\",\"totalCount\":null}}");
        RoutePage page = identity.agentMandates().listSessions(MANDATE_ID,
                IdentityAgentSessionFilter.create().status("active").limit(10));
        assertEquals(1, page.items().size());
        assertEquals("cur_test_9", page.nextCursor().orElse(null));
        assertEquals(MANDATES + "/" + MANDATE_ID + "/sessions?limit=10&status=active",
                transport.apiCalls().get(0).url);
        IdentityAgentMandatesClient mandates = identity.agentMandates();
        assertTrue(refused(() -> mandates.listSessions(MANDATE_ID, IdentityAgentSessionFilter.create()
                .status("not_found"))).contains("status must be one of"));
        assertTrue(refused(() -> mandates.listSessions(MANDATE_ID, IdentityAgentSessionFilter.create().limit(101)))
                .contains("limit must be an integer from 1 to 100"));
        assertTrue(refused(() -> mandates.listSessions("42")).contains("mandateId must be a UUID"));
        assertEquals(1, transport.apiCalls().size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void verifyCarriesTheSessionTokenAndRecordsFilterBySession() {
        transport.enqueue(200, "{\"success\":true,\"data\":{\"verificationId\":\"agv_0123456789abcdef0123456789abcdef\","
                + "\"replayed\":false,\"session\":{\"status\":\"active\",\"binding\":\"key_mismatch\"}}}");
        transport.enqueue(200, "{\"success\":true,\"data\":[{\"verificationId\":\"agv_0123456789abcdef0123456789abcdef\","
                + "\"sessionId\":\"" + SESSION_ID + "\"}],\"pageInfo\":{\"hasMore\":false,\"nextCursor\":null}}");
        IdentityAgentVerifyRequest request = IdentityAgentVerifyRequest.create("mcp", "verify-session-0001")
                .httpSignature(signature()).mandateId(MANDATE_ID).action("account.balance_read")
                .subjectRef("customer-test-42").sessionToken(TOKEN);
        assertFalse(request.toString().contains(TOKEN));
        Map<String, Object> answer = identity.agents().verify(request);
        assertEquals("key_mismatch", ((Map<String, Object>) answer.get("session")).get("binding"));
        assertEquals(TOKEN, Json.parseObject(transport.apiCalls().get(0).body).get("sessionToken"));
        RoutePage page = identity.agents().listVerifications(IdentityAgentVerificationFilter.create()
                .sessionId(SESSION_ID));
        assertEquals(SESSION_ID, page.items().get(0).get("sessionId"));
        assertEquals(GATEWAY + "/api/v1/identity/agents/verifications?sessionId=" + SESSION_ID,
                transport.apiCalls().get(1).url);

        IdentityAgentsClient agents = identity.agents();
        String message = refused(() -> agents.verify(IdentityAgentVerifyRequest.create("mcp", "verify-session-0002")
                .sessionToken("ags_short")));
        assertTrue(message.contains("sessionToken has an invalid format"));
        assertFalse(message.contains("ags_short"));
        assertTrue(refused(() -> agents.listVerifications(IdentityAgentVerificationFilter.create().sessionId("42")))
                .contains("sessionId must be a UUID"));
        assertEquals(2, transport.apiCalls().size());
    }

    private static Map<String, Object> normalized(Map<String, Object> body) {
        Map<String, Object> out = new java.util.LinkedHashMap<>(body);
        out.replaceAll((key, value) -> value instanceof Number ? ((Number) value).intValue() : value);
        return out;
    }
}
