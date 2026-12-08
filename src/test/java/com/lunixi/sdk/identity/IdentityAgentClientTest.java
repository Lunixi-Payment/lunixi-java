package com.lunixi.sdk.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.lunixi.sdk.LunixiClient;
import com.lunixi.sdk.LunixiConfig;
import com.lunixi.sdk.auth.CanonicalRequest;
import com.lunixi.sdk.auth.Ed25519KeyPair;
import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.exception.LunixiApiException;
import com.lunixi.sdk.http.RoutePage;
import com.lunixi.sdk.json.Json;
import com.lunixi.sdk.support.RecordingTransport;

/**
 * Agent verification and agent mandates. Contract source: api-gateway {@code identity-agent.controller.ts} /
 * {@code dtos/verify-agent.dto.ts} and {@code identity-agent-mandate.controller.ts} /
 * {@code dtos/create-agent-mandate.dto.ts}; the Node SDK's {@code identity-agent.test.js}. Every key, id, header and
 * reference here is made up.
 */
class IdentityAgentClientTest {

    static final String GATEWAY = "https://gateway.invalid";
    static final String MANDATES = GATEWAY + "/api/v1/identity/agent-mandates";
    static final String MANDATE_ID = "3b2e8f4a-1c5d-4e7f-9a0b-c1d2e3f4a5b6";

    static final String VERIFICATION = "{\"verificationId\":\"agv_0123456789abcdef0123456789abcdef\","
            + "\"snapshotId\":\"idsnp_agv_0123456789abcdef0123456789abcdef\",\"surface\":\"mcp\","
            + "\"agent\":{\"classification\":\"verified_agent\",\"declaredBy\":\"signature\",\"inputModes\":[],"
            + "\"humanEvidence\":\"not_measured\",\"mandate\":{\"status\":\"valid\",\"userConfirmed\":false},"
            + "\"evidence\":[],\"reasonCodes\":[],\"observations\":[]},\"mandateConsumption\":{\"requested\":true,"
            + "\"performed\":true,\"outcome\":\"allowed\",\"replayed\":false,\"status\":\"active\","
            + "\"remainingTotal\":\"187500\"},\"proof\":{\"verifiable\":true,\"token\":\"eyJhbGciOiJFUzI1NiJ9.e30.c2ln\","
            + "\"alg\":\"ES256\",\"kid\":\"kid-es-1\"},\"computedAt\":\"2026-12-08T10:00:00.000Z\","
            + "\"expiresAt\":\"2026-12-08T10:05:00.000Z\",\"replayed\":false}";

    static final String MANDATE = "{\"id\":\"" + MANDATE_ID + "\",\"status\":\"active\","
            + "\"subject\":{\"type\":\"account\",\"hash\":\"h_0f0f0f\"},"
            + "\"agent\":{\"issuerId\":\"agent.example\",\"actorId\":\"assistant-01\"},"
            + "\"limits\":{\"perTransactionMax\":\"50000\",\"totalMax\":\"200000\",\"currency\":\"TRY\",\"maxCount\":10},"
            + "\"usage\":{\"consumedTotal\":\"0\",\"consumedCount\":0,\"remainingTotal\":\"200000\"},"
            + "\"validUntil\":\"2027-01-08T00:00:00.000Z\",\"signingAlg\":\"HS256\",\"documentVerifiable\":false}";

    static final Instant VALID_UNTIL = Instant.parse("2027-01-08T00:00:00Z");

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
        return IdentityAgentHttpSignature.of("post", "shop.example.com", "/mcp?session=abc")
                .signature("sig1=:ZmFrZS1zaWduYXR1cmUtZm9yLXRlc3Rz:")
                .signatureInput("sig1=(\"@method\" \"@authority\" \"@path\" \"signature-agent\");created=1765180800;"
                        + "expires=1765181100;nonce=\"n-test-1\";keyid=\"kid-test\";tag=\"web-bot-auth\"")
                .signatureAgent("\"https://agent.example\"");
    }

    static IdentityAgentVerifyRequest base() {
        return IdentityAgentVerifyRequest.create("mcp", "agk_test-0002");
    }

    static IdentityAgentMandateRequest validMandate() {
        return IdentityAgentMandateRequest.create("customer-test-42", "agent.example")
                .limits("50000", "200000", "TRY").validUntil(VALID_UNTIL);
    }

    static String refused(Runnable call) {
        return assertThrows(ConfigurationException.class, call::run).getMessage();
    }

    @Test
    void identityExposesAgentsAndMandatesOnTheTable() {
        assertTrue(identity.agents() != null && identity.agentMandates() != null);
        assertEquals("/api/v1/identity/agents/verify", IdentityRoutes.route("verifyAgent").path());
        assertEquals(List.of("agentProof", "surface", "idempotencyKey"), IdentityRoutes.route("verifyAgent").required());
        assertEquals("/api/v1/identity/agent-mandates", IdentityRoutes.route("createAgentMandate").path());
        assertEquals(11, IdentityAgentValues.ErrorCode.ALL.size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void verifySendsTheForwardedSignatureMandateAndContextWithoutAnIdempotencyHeader() {
        transport.enqueue(200, "{\"success\":true,\"code\":\"identity.agent_verify.verified\",\"data\":"
                + VERIFICATION + "}");
        Map<String, Object> result = identity.agents().verify(IdentityAgentVerifyRequest.create("mcp", "agk_test-0001")
                .httpSignature(signature())
                .mandate(MANDATE_ID, "12500", "TRY")
                .subjectRef("customer-test-42")
                .toolName("start_payment").productContext("direct_api").recipientRef("merchant-order-1")
                .consume(true));
        assertEquals("verified_agent", ((Map<String, Object>) result.get("agent")).get("classification"));
        RecordingTransport.Call call = transport.onlyApiCall();
        assertEquals("POST", call.method);
        assertEquals(GATEWAY + "/api/v1/identity/agents/verify", call.url);
        assertNull(call.headers.get("Idempotency-Key"));
        assertNull(call.headers.get(CanonicalRequest.HEADER_SIGNATURE));
        Map<String, Object> body = Json.parseObject(call.body);
        assertEquals("agk_test-0001", body.get("idempotencyKey"));
        assertEquals("12500", body.get("amount"));
        Map<String, Object> httpSignature = (Map<String, Object>) ((Map<String, Object>) body.get("agentProof"))
                .get("httpSignature");
        assertEquals("POST", httpSignature.get("method"));
        assertEquals("/mcp?session=abc", httpSignature.get("path"));
        assertEquals(Boolean.TRUE, body.get("consume"));
        assertEquals("direct_api", ((Map<String, Object>) body.get("context")).get("productContext"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void noProofIsAnEmptyAgentProofAndVerificationFailedIsAnAnswer() {
        String failed = VERIFICATION.replace("\"verified_agent\"", "\"verification_failed\"")
                .replace("\"proof\":{\"verifiable\":true,\"token\":\"eyJhbGciOiJFUzI1NiJ9.e30.c2ln\",\"alg\":\"ES256\","
                        + "\"kid\":\"kid-es-1\"}", "\"proof\":{\"verifiable\":false,\"alg\":\"HS256\"}");
        transport.enqueue(200, "{\"success\":true,\"data\":" + failed + "}");
        Map<String, Object> result = identity.agents().verify(IdentityAgentVerifyRequest.create("api",
                "order-7f3a-0001"));
        assertEquals("verification_failed", ((Map<String, Object>) result.get("agent")).get("classification"));
        Map<String, Object> proof = (Map<String, Object>) result.get("proof");
        assertEquals(Boolean.FALSE, proof.get("verifiable"));
        assertFalse(proof.containsKey("token"));
        assertEquals(Map.of(), Json.parseObject(transport.onlyApiCall().body).get("agentProof"));
    }

    @Test
    void verifyRefusesWhatTheGatewayRefusesBeforeSending() {
        IdentityAgentsClient agents = identity.agents();
        assertTrue(refused(() -> agents.verify(IdentityAgentVerifyRequest.create("browser", "agk_test-0002")))
                .contains("surface must be one of api, mcp"));
        assertTrue(refused(() -> agents.verify(IdentityAgentVerifyRequest.create("mcp", "short")))
                .contains("idempotencyKey has an invalid format"));
        assertTrue(refused(() -> agents.verify(IdentityAgentVerifyRequest.create("mcp", null)))
                .contains("idempotencyKey is required"));
        assertTrue(refused(() -> agents.verify(base().mandateId(MANDATE_ID)))
                .contains("amount is required with mandateId"));
        assertTrue(refused(() -> agents.verify(base().amount("100"))).contains("amount and currency go together"));
        assertTrue(refused(() -> agents.verify(base().amount("12.50").currency("TRY")))
                .contains("canonical string in minor units"));
        assertTrue(refused(() -> agents.verify(base().amount("0").currency("TRY")))
                .contains("canonical string in minor units"));
        assertTrue(refused(() -> agents.verify(base().amount("125").currency("try")))
                .contains("currency has an invalid format"));
        assertTrue(refused(() -> agents.verify(base().mandate("not-a-uuid", "1", "TRY")))
                .contains("mandateId must be a UUID"));
        assertTrue(refused(() -> agents.verify(base().toolName("bad name"))).contains("context.toolName"));
        assertTrue(refused(() -> agents.verify(base().productContext("checkout")))
                .contains("context.productContext must be one of"));
        assertTrue(refused(() -> agents.verify(base().httpSignature(IdentityAgentHttpSignature.of("POST",
                "shop.example.com", "mcp")))).contains("must start with"));
        assertTrue(refused(() -> agents.verify(base().httpSignature(IdentityAgentHttpSignature.of(null,
                "shop.example.com", "/mcp")))).contains("agentProof.httpSignature.method is required"));
        assertThrows(ConfigurationException.class, () -> agents.verify(null));
        assertTrue(transport.apiCalls().isEmpty());
    }

    @Test
    void errorsNameTheFieldNeverTheSignatureOrReferenceValue() {
        String secret = "sig1=:c2VjcmV0LXNpZ25hdHVyZQ==:";
        String oversized = refused(() -> identity.agents().verify(IdentityAgentVerifyRequest.create("mcp",
                "agk_test-0003").httpSignature(signature().signature(secret.repeat(400)))));
        assertTrue(oversized.contains("agentProof.httpSignature.signature"), oversized);
        assertFalse(oversized.contains(secret), oversized);
        String spaced = refused(() -> identity.agents().verify(IdentityAgentVerifyRequest.create("mcp",
                "agk_test-0004").subjectRef(" customer-with-space ")));
        assertTrue(spaced.contains("subjectRef"), spaced);
        assertFalse(spaced.contains("customer-with-space"), spaced);
        assertFalse(signature().toString().contains("sig1"));
        assertTrue(transport.apiCalls().isEmpty());
    }

    @Test
    void gatewayErrorsPassThrough() {
        transport.enqueue(409, "{\"code\":\"identity.agent_verify.idempotency_conflict\","
                + "\"message\":\"Idempotency key was already used with a different request.\"}");
        LunixiApiException conflict = assertThrows(LunixiApiException.class,
                () -> identity.agents().verify(IdentityAgentVerifyRequest.create("mcp", "agk_test-0005")));
        assertEquals(409, conflict.statusCode());
        assertEquals(IdentityAgentValues.ErrorCode.VERIFY_IDEMPOTENCY_CONFLICT, conflict.code().orElse(null));
        transport.enqueue(503, "{\"code\":\"identity.agent_verify.verification_unavailable\","
                + "\"message\":\"Agent verification is temporarily unavailable.\"}");
        LunixiApiException down = assertThrows(LunixiApiException.class,
                () -> identity.agents().verify(IdentityAgentVerifyRequest.create("mcp", "agk_test-0006")));
        assertEquals(503, down.statusCode());
        assertEquals(IdentityAgentValues.ErrorCode.VERIFY_VERIFICATION_UNAVAILABLE, down.code().orElse(null));
    }

    @Test
    @SuppressWarnings("unchecked")
    void createSendsTheMandateWithStringLimits() {
        transport.enqueue(200, "{\"success\":true,\"code\":\"identity.agent_mandate.created\",\"data\":" + MANDATE
                + "}");
        Map<String, Object> mandate = identity.agentMandates().create(IdentityAgentMandateRequest
                .create("customer-test-42", "agent.example").actorId("assistant-01")
                .limits("50000", "200000", "TRY").maxCount(10)
                .productContexts(List.of("direct_api"))
                .validUntil(VALID_UNTIL));
        assertEquals(Boolean.FALSE, mandate.get("documentVerifiable"));
        assertFalse(mandate.containsKey("documentJws"));
        RecordingTransport.Call call = transport.onlyApiCall();
        assertEquals(MANDATES, call.url);
        assertNull(call.headers.get("Idempotency-Key"));
        Map<String, Object> body = Json.parseObject(call.body);
        Map<String, Object> limits = (Map<String, Object>) body.get("limits");
        assertEquals("50000", limits.get("perTransactionMax"));
        assertEquals("200000", limits.get("totalMax"));
        assertEquals("TRY", limits.get("currency"));
        assertEquals(10, ((Number) limits.get("maxCount")).intValue());
        assertEquals("2027-01-08T00:00:00.000Z", body.get("validUntil"));
        assertEquals(Map.of("type", "account", "id", "customer-test-42"), body.get("subject"));
        assertEquals(Map.of("productContexts", List.of("direct_api")), body.get("scope"));
    }

    @Test
    void createRefusesBadLimitsAndFieldsBeforeSending() {
        IdentityAgentMandatesClient mandates = identity.agentMandates();
        assertTrue(refused(() -> mandates.create(validMandate().limits("300000", "200000", "TRY")))
                .contains("cannot exceed"));
        assertTrue(refused(() -> mandates.create(validMandate().limits("50000", "2000.00", "TRY")))
                .contains("limits.totalMax must be a canonical string"));
        assertTrue(refused(() -> mandates.create(validMandate().maxCount(0))).contains("limits.maxCount"));
        assertTrue(refused(() -> mandates.create(validMandate().productContexts(List.of("checkout"))))
                .contains("scope.productContexts[0]"));
        assertTrue(refused(() -> mandates.create(validMandate().recipientRefs(List.of("order-1", ""))))
                .contains("scope.recipientRefs[1]"));
        assertTrue(refused(() -> mandates.create(IdentityAgentMandateRequest.create("customer-test-42", "bad issuer")
                .limits("50000", "200000", "TRY").validUntil(VALID_UNTIL))).contains("agent.issuerId"));
        assertTrue(refused(() -> mandates.create(IdentityAgentMandateRequest.create(null, "agent.example")
                .limits("50000", "200000", "TRY").validUntil(VALID_UNTIL))).contains("subject.id is required"));
        assertTrue(refused(() -> mandates.create(validMandate().validUntil(null))).contains("validUntil is required"));
        assertTrue(transport.apiCalls().isEmpty());
    }

    @Test
    void getListIterateAndRevoke() {
        transport.enqueue(200, "{\"success\":true,\"data\":" + MANDATE + "}");
        Map<String, Object> one = identity.agentMandates().get(MANDATE_ID);
        assertEquals(MANDATE_ID, one.get("id"));
        assertEquals(MANDATES + "/" + MANDATE_ID, transport.apiCalls().get(0).url);

        transport.enqueue(200, "{\"success\":true,\"data\":[" + MANDATE + "],\"pageInfo\":{\"hasMore\":true,"
                + "\"nextCursor\":\"cur_test_2\",\"totalCount\":null}}");
        RoutePage first = identity.agentMandates().list(IdentityAgentMandateFilter.create().limit(1).status("active"));
        assertEquals(MANDATES + "?limit=1&status=active", transport.apiCalls().get(1).url);
        assertEquals(1, first.items().size());
        assertEquals("cur_test_2", first.nextCursor().orElse(null));
        assertTrue(first.hasMore());

        transport.enqueue(200, "{\"success\":true,\"data\":[" + MANDATE + "],\"pageInfo\":{\"hasMore\":true,"
                + "\"nextCursor\":\"cur_test_2\",\"totalCount\":null}}");
        transport.enqueue(200, "{\"success\":true,\"data\":[" + MANDATE.replace("\"active\"", "\"revoked\"")
                + "],\"pageInfo\":{\"hasMore\":false,\"nextCursor\":null,\"totalCount\":null}}");
        List<Object> statuses = new ArrayList<>();
        identity.agentMandates().iterate(IdentityAgentMandateFilter.create().limit(1))
                .forEach(mandate -> statuses.add(mandate.get("status")));
        assertEquals(List.of("active", "revoked"), statuses);
        assertEquals(MANDATES + "?limit=1", transport.apiCalls().get(2).url);
        assertEquals(MANDATES + "?limit=1&cursor=cur_test_2", transport.apiCalls().get(3).url);

        transport.enqueue(200, "{\"success\":true,\"data\":" + MANDATE.replace("\"active\"", "\"revoked\"") + "}");
        Map<String, Object> revoked = identity.agentMandates().revoke(MANDATE_ID, "user_request");
        assertEquals("revoked", revoked.get("status"));
        RecordingTransport.Call revoke = transport.apiCalls().get(4);
        assertEquals(MANDATES + "/" + MANDATE_ID + "/revoke", revoke.url);
        assertEquals(Map.of("reason", "user_request"), Json.parseObject(revoke.body));
        transport.enqueue(200, "{\"success\":true,\"data\":" + MANDATE + "}");
        identity.agentMandates().revoke(MANDATE_ID);
        assertEquals(Map.of(), Json.parseObject(transport.apiCalls().get(5).body));

        assertTrue(refused(() -> identity.agentMandates().get("42")).contains("mandateId must be a UUID"));
        assertTrue(refused(() -> identity.agentMandates().list(IdentityAgentMandateFilter.create().limit(101)))
                .contains("limit must be an integer"));
        assertTrue(refused(() -> identity.agentMandates().list(IdentityAgentMandateFilter.create().status("deleted")))
                .contains("status must be one of"));
        assertTrue(refused(() -> identity.agentMandates().revoke(MANDATE_ID, "r".repeat(257)))
                .contains("reason is longer than 256"));
        assertEquals(6, transport.apiCalls().size());
    }

    @Test
    void aMandateThatIsNotFoundThrowsAnApiErrorWith404() {
        String notFound = "{\"success\":false,\"code\":\"identity.agent_mandate.not_found\","
                + "\"message\":\"Agent mandate not found.\",\"meta\":{\"statusCode\":404}}";
        List<Supplier<Object>> calls = List.of(
                () -> identity.agentMandates().get(MANDATE_ID),
                () -> identity.agentMandates().revoke(MANDATE_ID),
                () -> identity.agentMandates().list());
        for (Supplier<Object> call : calls) {
            transport.enqueue(200, notFound);
            LunixiApiException error = assertThrows(LunixiApiException.class, call::get);
            assertEquals(404, error.statusCode());
            assertEquals(IdentityAgentValues.ErrorCode.MANDATE_NOT_FOUND, error.code().orElse(null));
        }
    }
}
