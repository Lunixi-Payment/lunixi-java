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
        assertEquals(49, IdentityAgentValues.ErrorCode.ALL.size());
        assertEquals(76, IdentityAgentValues.ACTIONS.size());
        assertEquals(14, IdentityAgentValues.ACTION_FAMILIES.size());
        assertEquals(31, IdentityAgentValues.MANDATE_REASON_CODES.size());
        assertEquals(List.of("reserved", "committed", "released", "expired", "rejected"),
                IdentityAgentValues.RESERVATION_STATUSES);
        assertEquals("/api/v1/identity/agents/reservations/:reservationId/commit",
                IdentityRoutes.route("commitAgentReservation").path());
        assertEquals(List.of("idempotencyKey"), IdentityRoutes.route("releaseAgentReservation").required());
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
                .create("customer-test-42", "agent.example")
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
        // A mandate is granted to the publisher's agent: only issuerId is sent.
        assertEquals(Map.of("issuerId", "agent.example"), body.get("agent"));
        // A mandate created before actors were removed still shows agent.actorId in the view.
        assertEquals("assistant-01", ((Map<String, Object>) mandate.get("agent")).get("actorId"));
        // The request type has no way to name an agent actor (the server refuses agent.actorId).
        assertThrows(NoSuchMethodException.class,
                () -> IdentityAgentMandateRequest.class.getMethod("actorId", String.class));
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

    static final String RESERVATION_ID = "7c9e6679-7425-40de-944b-e07fc1f90ae7";
    static final String DIGEST = "sha256:" + "0f".repeat(32);
    static final String STEP = "{\"mandateId\":\"" + MANDATE_ID + "\",\"reservationId\":\"" + RESERVATION_ID
            + "\",\"outcome\":\"committed\",\"applied\":true,\"replayed\":false,"
            + "\"reservationStatus\":\"committed\",\"status\":\"active\",\"consumedTotal\":\"12500\","
            + "\"consumedCount\":1,\"availableTotal\":\"187500\"}";

    @Test
    @SuppressWarnings("unchecked")
    void verifySendsReserveActionDigestAndTheScopeContext() {
        String reserved = VERIFICATION.replace("\"proof\":", "\"mandateReservation\":{\"requested\":true,"
                + "\"performed\":true,\"outcome\":\"allowed\",\"reservationId\":\"" + RESERVATION_ID + "\","
                + "\"expiresAt\":\"2026-12-08T10:02:00.000Z\",\"reservationStatus\":\"reserved\","
                + "\"replayed\":false,\"status\":\"active\",\"availableTotal\":\"187500\","
                + "\"futureField\":1},\"proof\":");
        transport.enqueue(200, "{\"success\":true,\"data\":" + reserved + "}");
        Map<String, Object> result = identity.agents().verify(base().httpSignature(signature())
                .mandate(MANDATE_ID, "12500", "TRY").subjectRef("customer-test-42")
                .action("transfer.fast").argumentsDigest(DIGEST).reserve(true).reserveTtlSeconds(120)
                .accountRef("account-001").lookbackDays(0).instrumentRef("instrument-001")
                .institutionRef("institution-001"));
        assertEquals(RESERVATION_ID, ((Map<String, Object>) result.get("mandateReservation")).get("reservationId"));
        Map<String, Object> body = Json.parseObject(transport.onlyApiCall().body);
        assertEquals(Boolean.TRUE, body.get("reserve"));
        assertEquals(120, ((Number) body.get("reserveTtlSeconds")).intValue());
        assertEquals("transfer.fast", body.get("action"));
        assertEquals(DIGEST, body.get("argumentsDigest"));
        assertFalse(body.containsKey("consume"));
        Map<String, Object> context = (Map<String, Object>) body.get("context");
        assertEquals("account-001", context.get("accountRef"));
        assertEquals(0, ((Number) context.get("lookbackDays")).intValue());
        assertEquals("instrument-001", context.get("instrumentRef"));
        assertEquals("institution-001", context.get("institutionRef"));
    }

    @Test
    void anActionThatMovesNoMoneyNeedsNoAmountWithAMandate() {
        transport.enqueue(200, "{\"success\":true,\"data\":" + VERIFICATION + "}");
        identity.agents().verify(base().mandateId(MANDATE_ID).action("account.balance_read")
                .accountRef("account-001"));
        Map<String, Object> body = Json.parseObject(transport.onlyApiCall().body);
        assertFalse(body.containsKey("amount"));
        assertFalse(body.containsKey("currency"));
        transport.enqueue(200, "{\"success\":true,\"data\":" + VERIFICATION + "}");
        identity.agents().verify(base().mandateId(MANDATE_ID).action("custom:loyalty-lookup"));
        transport.enqueue(200, "{\"success\":true,\"data\":" + VERIFICATION + "}");
        identity.agents().verify(base().mandateId(MANDATE_ID).action("unlisted.read_only"));
        assertEquals(3, transport.apiCalls().size());
    }

    @Test
    void verifyRefusesTheNewFieldsBeforeSending() {
        IdentityAgentsClient agents = identity.agents();
        assertTrue(refused(() -> agents.verify(base().reserve(true).consume(true)))
                .contains("reserve and consume cannot both be true"));
        assertTrue(refused(() -> agents.verify(base().reserveTtlSeconds(120)))
                .contains("reserveTtlSeconds is only accepted with reserve(true)"));
        assertTrue(refused(() -> agents.verify(base().reserve(false).reserveTtlSeconds(120)))
                .contains("reserveTtlSeconds is only accepted with reserve(true)"));
        assertTrue(refused(() -> agents.verify(base().reserve(true).reserveTtlSeconds(9)))
                .contains("reserveTtlSeconds must be an integer from 10 to 900"));
        assertTrue(refused(() -> agents.verify(base().reserve(true).reserveTtlSeconds(901)))
                .contains("reserveTtlSeconds must be an integer from 10 to 900"));
        assertTrue(refused(() -> agents.verify(base().action("Transfer.Fast"))).contains("action has an invalid format"));
        assertTrue(refused(() -> agents.verify(base().action("transfer"))).contains("action has an invalid format"));
        assertTrue(refused(() -> agents.verify(base().action("custom:"))).contains("action has an invalid format"));
        assertTrue(refused(() -> agents.verify(base().argumentsDigest("sha256:" + "0F".repeat(32))))
                .contains("argumentsDigest has an invalid format"));
        assertTrue(refused(() -> agents.verify(base().argumentsDigest("0f".repeat(32))))
                .contains("argumentsDigest has an invalid format"));
        assertTrue(refused(() -> agents.verify(base().mandateId(MANDATE_ID)))
                .contains("amount is required with mandateId"));
        assertTrue(refused(() -> agents.verify(base().action("transfer.fast").amount("100")))
                .contains("amount and currency go together"));
        assertTrue(refused(() -> agents.verify(base().lookbackDays(-1))).contains("context.lookbackDays"));
        assertTrue(refused(() -> agents.verify(base().lookbackDays(3661))).contains("context.lookbackDays"));
        String spaced = refused(() -> agents.verify(base().accountRef(" account-with-space ")));
        assertTrue(spaced.contains("context.accountRef"), spaced);
        assertFalse(spaced.contains("account-with-space"), spaced);
        assertTrue(refused(() -> agents.verify(base().instrumentRef("i".repeat(257)))).contains("context.instrumentRef"));
        assertTrue(refused(() -> agents.verify(base().institutionRef(" "))).contains("context.institutionRef"));
        assertTrue(transport.apiCalls().isEmpty());
    }

    @Test
    @SuppressWarnings("unchecked")
    void commitAndReleaseGoToTheReservationRoutes() {
        transport.enqueue(200, "{\"success\":true,\"code\":\"identity.agent_mandate.reservation_committed\","
                + "\"data\":" + STEP + "}");
        Map<String, Object> committed = identity.agents().commitReservation(RESERVATION_ID,
                IdentityAgentReservationCommit.create("commit-test-0001").amount("12500").argumentsDigest(DIGEST));
        assertEquals("committed", committed.get("outcome"));
        RecordingTransport.Call commit = transport.apiCalls().get(0);
        assertEquals("POST", commit.method);
        assertEquals(GATEWAY + "/api/v1/identity/agents/reservations/" + RESERVATION_ID + "/commit", commit.url);
        assertNull(commit.headers.get("Idempotency-Key"));
        assertEquals(Map.of("amount", "12500", "argumentsDigest", DIGEST, "idempotencyKey", "commit-test-0001"),
                Json.parseObject(commit.body));

        transport.enqueue(200, "{\"success\":true,\"code\":\"identity.agent_mandate.release_rejected\","
                + "\"data\":" + STEP.replace("\"outcome\":\"committed\",\"applied\":true",
                        "\"outcome\":\"reservation_committed\",\"applied\":false") + "}");
        Map<String, Object> released = identity.agents().releaseReservation(RESERVATION_ID, "release-test-0001");
        assertEquals(Boolean.FALSE, released.get("applied"));
        RecordingTransport.Call release = transport.apiCalls().get(1);
        assertEquals(GATEWAY + "/api/v1/identity/agents/reservations/" + RESERVATION_ID + "/release", release.url);
        assertEquals(Map.of("idempotencyKey", "release-test-0001"), Json.parseObject(release.body));

        transport.enqueue(200, "{\"success\":true,\"data\":" + STEP + "}");
        identity.agents().commitReservation(RESERVATION_ID, IdentityAgentReservationCommit.create("commit-test-0002"));
        assertEquals(Map.of("idempotencyKey", "commit-test-0002"), Json.parseObject(transport.apiCalls().get(2).body));
    }

    @Test
    void commitAndReleaseRefuseBadInputBeforeSending() {
        IdentityAgentsClient agents = identity.agents();
        IdentityAgentReservationCommit commit = IdentityAgentReservationCommit.create("commit-test-0001");
        assertTrue(refused(() -> agents.commitReservation("42", commit)).contains("reservationId must be a UUID"));
        assertTrue(refused(() -> agents.releaseReservation(null, "release-test-0001"))
                .contains("reservationId must be a UUID"));
        assertTrue(refused(() -> agents.commitReservation(RESERVATION_ID, null)).contains("must be an object"));
        assertTrue(refused(() -> agents.commitReservation(RESERVATION_ID, IdentityAgentReservationCommit.create("x")))
                .contains("idempotencyKey has an invalid format"));
        assertTrue(refused(() -> agents.commitReservation(RESERVATION_ID, IdentityAgentReservationCommit
                .create("commit-test-0001").amount("125.00"))).contains("amount must be a canonical string"));
        assertTrue(refused(() -> agents.commitReservation(RESERVATION_ID, IdentityAgentReservationCommit
                .create("commit-test-0001").argumentsDigest("sha256:abc"))).contains("argumentsDigest"));
        assertTrue(refused(() -> agents.releaseReservation(RESERVATION_ID, null)).contains("idempotencyKey is required"));
        assertTrue(transport.apiCalls().isEmpty());
    }

    @Test
    void aReservationThatIsNotFoundThrowsAnApiErrorWith404() {
        String notFound = "{\"success\":false,\"code\":\"identity.agent_mandate.reservation_not_found\","
                + "\"message\":\"Agent mandate reservation not found.\",\"meta\":{\"statusCode\":404}}";
        List<Supplier<Object>> calls = List.of(
                () -> identity.agents().commitReservation(RESERVATION_ID,
                        IdentityAgentReservationCommit.create("commit-test-0001")),
                () -> identity.agents().releaseReservation(RESERVATION_ID, "release-test-0001"));
        for (Supplier<Object> call : calls) {
            transport.enqueue(404, notFound);
            LunixiApiException error = assertThrows(LunixiApiException.class, call::get);
            assertEquals(404, error.statusCode());
            assertEquals(IdentityAgentValues.ErrorCode.RESERVATION_NOT_FOUND, error.code().orElse(null));
            transport.enqueue(200, notFound);
            LunixiApiException tolerated = assertThrows(LunixiApiException.class, call::get);
            assertEquals(404, tolerated.statusCode());
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void createSendsActionsToolsAudienceVelocityAndConfirmationAbove() {
        String scoped = MANDATE.replace("\"documentVerifiable\":false}", "\"documentVerifiable\":false,"
                + "\"actions\":[{\"code\":\"account.transactions_read\",\"limits\":{\"dataScope\":"
                + "{\"accountHashes\":[\"h_0a0a0a\"],\"lookbackDays\":90}}}],\"tools\":[\"read_transactions\"],"
                + "\"audience\":\"mcp.example.com\",\"velocity\":[{\"windowSeconds\":86400,\"maxCount\":5}],"
                + "\"confirmationAbove\":\"0\",\"actionCatalogVersion\":1,\"actionUsage\":{\"transfer.fast\":"
                + "{\"consumedTotal\":\"0\",\"consumedCount\":0}},\"futureField\":true}");
        transport.enqueue(200, "{\"success\":true,\"data\":" + scoped + "}");
        Map<String, Object> mandate = identity.agentMandates().create(validMandate()
                .actions(List.of(
                        IdentityAgentMandateAction.create("transfer.fast").perTransactionMax("25000")
                                .totalMax("100000").maxCount(20).recipientRefs(List.of("payee-001"))
                                .instrumentRefs(List.of("instrument-001")).institutionRefs(List.of("institution-001"))
                                .requiresConfirmation(true),
                        IdentityAgentMandateAction.create("account.transactions_read")
                                .accountRefs(List.of("account-001")).lookbackDays(90),
                        IdentityAgentMandateAction.create("custom:gift_card_order").nature("money_movement")
                                .limitForms(List.of("amount", "count")).risk("medium").reversible(false)))
                .tools(List.of("create_transfer", "read_transactions"))
                .audience("mcp.example.com")
                .velocity(List.of(IdentityAgentMandateVelocity.create(86_400).maxAmount("100000").maxCount(5),
                        IdentityAgentMandateVelocity.create(3_600).maxCount(2)))
                .confirmationAbove("0"));
        assertEquals(1, ((Number) mandate.get("actionCatalogVersion")).intValue());
        Map<String, Object> body = Json.parseObject(transport.onlyApiCall().body);
        List<Map<String, Object>> actions = (List<Map<String, Object>>) body.get("actions");
        assertEquals(3, actions.size());
        Map<String, Object> transfer = actions.get(0);
        assertEquals("transfer.fast", transfer.get("code"));
        assertEquals(Boolean.TRUE, transfer.get("requiresConfirmation"));
        assertFalse(transfer.containsKey("attributes"));
        Map<String, Object> transferLimits = (Map<String, Object>) transfer.get("limits");
        assertEquals("25000", transferLimits.get("perTransactionMax"));
        assertEquals("100000", transferLimits.get("totalMax"));
        assertEquals(20, ((Number) transferLimits.get("maxCount")).intValue());
        assertEquals(Map.of("recipientRefs", List.of("payee-001"), "instrumentRefs", List.of("instrument-001"),
                "institutionRefs", List.of("institution-001")), transferLimits.get("allowList"));
        Map<String, Object> read = (Map<String, Object>) actions.get(1).get("limits");
        assertEquals(List.of("account-001"), ((Map<String, Object>) read.get("dataScope")).get("accountRefs"));
        assertEquals(90, ((Number) ((Map<String, Object>) read.get("dataScope")).get("lookbackDays")).intValue());
        assertEquals(Map.of("nature", "money_movement", "limitForms", List.of("amount", "count"), "risk", "medium",
                "reversible", false), actions.get(2).get("attributes"));
        assertEquals(List.of("create_transfer", "read_transactions"), body.get("tools"));
        assertEquals("mcp.example.com", body.get("audience"));
        List<Map<String, Object>> velocity = (List<Map<String, Object>>) body.get("velocity");
        assertEquals("100000", velocity.get(0).get("maxAmount"));
        assertEquals(2, ((Number) velocity.get(1).get("maxCount")).intValue());
        assertFalse(velocity.get(1).containsKey("maxAmount"));
        assertEquals("0", body.get("confirmationAbove"));
    }

    @Test
    void createRefusesBadActionsToolsAndVelocityBeforeSending() {
        IdentityAgentMandatesClient mandates = identity.agentMandates();
        assertTrue(refused(() -> mandates.create(validMandate().actions(List.of()))).contains("actions must be a list"));
        List<IdentityAgentMandateAction> many = new ArrayList<>();
        for (int index = 0; index < 51; index++) {
            many.add(IdentityAgentMandateAction.create("custom:action-" + index));
        }
        assertTrue(refused(() -> mandates.create(validMandate().actions(many))).contains("1 to 50 entries"));
        assertTrue(refused(() -> mandates.create(validMandate().actions(List.of(
                IdentityAgentMandateAction.create("Transfer"))))).contains("actions[0].code has an invalid format"));
        assertTrue(refused(() -> mandates.create(validMandate().actions(List.of(
                IdentityAgentMandateAction.create("transfer.fast"), IdentityAgentMandateAction.create("transfer.fast")))))
                .contains("actions[1].code is listed twice"));
        assertTrue(refused(() -> mandates.create(validMandate().actions(List.of(
                IdentityAgentMandateAction.create("custom:x").nature("payment")))))
                .contains("actions[0].attributes.nature must be one of"));
        assertTrue(refused(() -> mandates.create(validMandate().actions(List.of(
                IdentityAgentMandateAction.create("custom:x").limitForms(List.of())))))
                .contains("actions[0].attributes.limitForms must be a list of 1 to 4 entries"));
        assertTrue(refused(() -> mandates.create(validMandate().actions(List.of(
                IdentityAgentMandateAction.create("custom:x").limitForms(List.of("amount", "size"))))))
                .contains("actions[0].attributes.limitForms[1] must be one of"));
        assertTrue(refused(() -> mandates.create(validMandate().actions(List.of(
                IdentityAgentMandateAction.create("custom:x").risk("critical")))))
                .contains("actions[0].attributes.risk must be one of"));
        assertTrue(refused(() -> mandates.create(validMandate().actions(List.of(
                IdentityAgentMandateAction.create("transfer.fast").perTransactionMax("300").totalMax("200")))))
                .contains("actions[0].limits.perTransactionMax cannot exceed"));
        assertTrue(refused(() -> mandates.create(validMandate().actions(List.of(
                IdentityAgentMandateAction.create("transfer.fast").totalMax("0")))))
                .contains("actions[0].limits.totalMax must be a canonical string"));
        assertTrue(refused(() -> mandates.create(validMandate().actions(List.of(
                IdentityAgentMandateAction.create("transfer.fast").maxCount(0))))).contains("actions[0].limits.maxCount"));
        assertTrue(refused(() -> mandates.create(validMandate().actions(List.of(
                IdentityAgentMandateAction.create("account.balance_read").lookbackDays(0)))))
                .contains("actions[0].limits.dataScope.lookbackDays must be an integer from 1 to 3660"));
        assertTrue(refused(() -> mandates.create(validMandate().actions(List.of(
                IdentityAgentMandateAction.create("account.balance_read").accountRefs(List.of())))))
                .contains("actions[0].limits.dataScope.accountRefs must be a list of 1 to 50 entries"));
        String spaced = refused(() -> mandates.create(validMandate().actions(List.of(
                IdentityAgentMandateAction.create("transfer.fast").recipientRefs(List.of(" payee-secret "))))));
        assertTrue(spaced.contains("actions[0].limits.allowList.recipientRefs[0]"), spaced);
        assertFalse(spaced.contains("payee-secret"), spaced);
        assertTrue(refused(() -> mandates.create(validMandate().tools(List.of()))).contains("tools must be a list"));
        assertTrue(refused(() -> mandates.create(validMandate().tools(List.of("ok", "bad tool"))))
                .contains("tools[1] has an invalid format"));
        assertTrue(refused(() -> mandates.create(validMandate().audience("a".repeat(261))))
                .contains("audience is longer than 260"));
        assertTrue(refused(() -> mandates.create(validMandate().velocity(List.of()))).contains("velocity must be a list"));
        assertTrue(refused(() -> mandates.create(validMandate().velocity(List.of(
                IdentityAgentMandateVelocity.create(59).maxCount(1))))).contains("velocity[0].windowSeconds"));
        assertTrue(refused(() -> mandates.create(validMandate().velocity(List.of(
                IdentityAgentMandateVelocity.create(2_678_401).maxCount(1))))).contains("velocity[0].windowSeconds"));
        assertTrue(refused(() -> mandates.create(validMandate().velocity(List.of(
                IdentityAgentMandateVelocity.create(3_600))))).contains("velocity[0] needs maxAmount or maxCount"));
        assertTrue(refused(() -> mandates.create(validMandate().velocity(List.of(
                IdentityAgentMandateVelocity.create(3_600).maxCount(1),
                IdentityAgentMandateVelocity.create(3_600).maxAmount("100"))))).contains("listed twice"));
        assertTrue(refused(() -> mandates.create(validMandate().velocity(List.of(
                IdentityAgentMandateVelocity.create(3_600).maxAmount("1e3"))))).contains("velocity[0].maxAmount"));
        List<IdentityAgentMandateVelocity> six = new ArrayList<>();
        for (int index = 0; index < 6; index++) {
            six.add(IdentityAgentMandateVelocity.create(60 + index).maxCount(1));
        }
        assertTrue(refused(() -> mandates.create(validMandate().velocity(six))).contains("1 to 5 entries"));
        assertTrue(refused(() -> mandates.create(validMandate().confirmationAbove("-1")))
                .contains("confirmationAbove must be a non-negative canonical string"));
        assertTrue(refused(() -> mandates.create(validMandate().confirmationAbove("01")))
                .contains("confirmationAbove must be a non-negative canonical string"));
        assertTrue(transport.apiCalls().isEmpty());
    }
}
