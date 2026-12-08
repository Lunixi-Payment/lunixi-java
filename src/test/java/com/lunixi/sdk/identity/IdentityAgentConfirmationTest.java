package com.lunixi.sdk.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.lunixi.sdk.LunixiClient;
import com.lunixi.sdk.LunixiConfig;
import com.lunixi.sdk.auth.Ed25519KeyPair;
import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.exception.LunixiApiException;
import com.lunixi.sdk.http.Route;
import com.lunixi.sdk.http.RoutePage;
import com.lunixi.sdk.json.Json;
import com.lunixi.sdk.support.RecordingTransport;

/**
 * User confirmation (passkey), the agent policy recommendation, verification records and the body digest. Contract
 * source: api-gateway {@code identity-agent-confirmation-key.controller.ts}, {@code identity-agent.controller.ts},
 * {@code identity-agent-mandate.controller.ts} and their DTOs ({@code agent-confirmation.dto.ts},
 * {@code agent-confirmation-assertion.dto.ts}, {@code query-agent-verification.dto.ts},
 * {@code verify-agent.dto.ts}). Every key, id, credential and reference here is made up.
 */
class IdentityAgentConfirmationTest {

    static final String GATEWAY = "https://gateway.invalid";
    static final String AGENTS = GATEWAY + "/api/v1/identity/agents";
    static final String MANDATES = GATEWAY + "/api/v1/identity/agent-mandates";
    static final String KEYS = GATEWAY + "/api/v1/identity/agent-confirmation-keys";
    static final String MANDATE_ID = "3b2e8f4a-1c5d-4e7f-9a0b-c1d2e3f4a5b6";
    static final String RESERVATION_ID = "7c9e6679-7425-40de-944b-e07fc1f90ae7";
    static final String KEY_ID = "5f0c3b1e-2a4d-4c6e-8f10-a2b3c4d5e6f7";
    static final String CHALLENGE_ID = "9a8b7c6d-5e4f-4a3b-8c2d-1e0f9a8b7c6d";
    static final String VERIFICATION_ID = "agv_0123456789abcdef0123456789abcdef";
    static final String DIGEST = "sha256:" + "0f".repeat(32);
    static final Instant VALID_UNTIL = Instant.parse("2027-01-08T00:00:00Z");

    static final String CHALLENGE = "{\"challengeId\":\"" + CHALLENGE_ID + "\",\"challenge\":\"Y2hhbGxlbmdlLXRlc3Q\","
            + "\"purpose\":\"mandate_create\",\"expiresAt\":\"2026-12-08T10:05:00.000Z\"}";
    static final String KEY = "{\"id\":\"" + KEY_ID + "\",\"status\":\"active\",\"subject\":{\"type\":\"account\","
            + "\"hash\":\"h_0a0a0a\"},\"credentialIdHash\":\"c_0b0b0b\",\"algorithm\":\"ES256\","
            + "\"rpId\":\"shop.example.com\",\"createdBy\":\"api_key\",\"createdAt\":\"2026-12-08T10:00:00.000Z\","
            + "\"lastUsedAt\":null,\"revokedAt\":null}";
    static final String STEP = "{\"mandateId\":\"" + MANDATE_ID + "\",\"reservationId\":\"" + RESERVATION_ID
            + "\",\"outcome\":\"committed\",\"applied\":true,\"replayed\":false,"
            + "\"reservationStatus\":\"committed\",\"status\":\"active\",\"consumedTotal\":\"12500\","
            + "\"consumedCount\":1,\"availableTotal\":\"187500\",\"confirmationRequired\":true,\"userConfirmed\":true}";

    RecordingTransport transport;
    IdentityClient identity;

    @BeforeEach
    void setUp() {
        transport = new RecordingTransport("/api/v1/auth/token", "fixture-only");
        identity = LunixiClient.create(LunixiConfig.builder().baseUrl(GATEWAY).keyId("test-key")
                .privateKey(Ed25519KeyPair.generate().privateKeyPem()).transport(transport).maxRetries(0).build())
                .identity();
    }

    static IdentityAgentConfirmation assertion() {
        return IdentityAgentConfirmation.webauthn(CHALLENGE_ID, "Y3JlZC10ZXN0LTAx", "eyJ0eXBlIjoid2ViYXV0aG4uZ2V0In0",
                "AAAAAAAAAAAAAAAAAAAA", "c2lnbmF0dXJlLXRlc3Q");
    }

    static Map<String, Object> jwk() {
        Map<String, Object> jwk = new LinkedHashMap<>();
        jwk.put("kty", "EC");
        jwk.put("crv", "P-256");
        jwk.put("x", "eC1jb29yZGluYXRlLXRlc3Q");
        jwk.put("y", "eS1jb29yZGluYXRlLXRlc3Q");
        return jwk;
    }

    static IdentityAgentConfirmationKeyRequest key() {
        return IdentityAgentConfirmationKeyRequest.create("customer-test-42", "Y3JlZC10ZXN0LTAx", jwk(), "ES256",
                "shop.example.com");
    }

    static IdentityAgentMandateRequest mandate() {
        return IdentityAgentMandateRequest.create("customer-test-42", "agent.example")
                .limits("50000", "200000", "TRY").confirmationAbove("0").validUntil(VALID_UNTIL);
    }

    static String refused(Runnable call) {
        return assertThrows(ConfigurationException.class, call::run).getMessage();
    }

    @Test
    void theNewRoutesAreOnTheTable() {
        assertTrue(identity.agentConfirmationKeys() != null);
        Map<String, String[]> expected = new LinkedHashMap<>();
        expected.put("registerAgentConfirmationKey", new String[] {"POST", "/api/v1/identity/agent-confirmation-keys"});
        expected.put("listAgentConfirmationKeys",
                new String[] {"POST", "/api/v1/identity/agent-confirmation-keys/query"});
        expected.put("revokeAgentConfirmationKey",
                new String[] {"POST", "/api/v1/identity/agent-confirmation-keys/:keyId/revoke"});
        expected.put("createAgentMandateConfirmationChallenge",
                new String[] {"POST", "/api/v1/identity/agent-mandates/confirmation-challenges"});
        expected.put("listAgentMandateReservations",
                new String[] {"GET", "/api/v1/identity/agent-mandates/:mandateId/reservations"});
        expected.put("createAgentReservationConfirmationChallenge",
                new String[] {"POST", "/api/v1/identity/agents/reservations/:reservationId/confirmation-challenge"});
        expected.put("listAgentVerifications", new String[] {"GET", "/api/v1/identity/agents/verifications"});
        expected.put("getAgentVerification",
                new String[] {"GET", "/api/v1/identity/agents/verifications/:verificationId"});
        expected.put("getAgentPolicy", new String[] {"GET", "/api/v1/identity/agents/policy"});
        for (Map.Entry<String, String[]> row : expected.entrySet()) {
            Route route = IdentityRoutes.route(row.getKey());
            assertEquals(row.getValue()[0], route.method(), row.getKey());
            assertEquals(row.getValue()[1], route.path(), row.getKey());
        }
        assertTrue(IdentityRoutes.AGENT_MANDATE_CREATE_FIELDS.contains("confirmation"));
        assertEquals(List.of("amount", "argumentsDigest", "idempotencyKey", "confirmation", "currency", "action",
                "recipientRef", "agentKeyId"), IdentityRoutes.AGENT_RESERVATION_COMMIT_FIELDS);
        assertFalse(IdentityRoutes.route("createAgentMandateConfirmationChallenge").optional().contains("confirmation"));
        assertEquals(List.of("allow", "deny", "require_confirmation"), IdentityAgentValues.RECOMMENDATION_DECISIONS);
        assertEquals(List.of("strict", "balanced", "observe"), IdentityAgentValues.POLICY_PRESETS);
        assertEquals(List.of("ES256", "RS256", "EdDSA"), IdentityAgentValues.CONFIRMATION_ALGORITHMS);
        assertEquals(List.of("active", "revoked"), IdentityAgentValues.CONFIRMATION_KEY_STATUSES);
        assertEquals(List.of("sha-256", "sha-512"), IdentityAgentValues.CONTENT_DIGEST_ALGORITHMS);
        assertEquals(17, IdentityAgentValues.CONFIRMATION_REASON_CODES.size());
        assertEquals(9, IdentityAgentValues.RECOMMENDATION_REASON_CODES.size());
        assertEquals(7, IdentityAgentValues.CONTENT_DIGEST_REASON_CODES.size());
        assertTrue(IdentityAgentValues.RESERVATION_OUTCOMES.containsAll(
                List.of("confirmation_required", "confirmation_invalid")));
        assertTrue(IdentityAgentValues.MANDATE_REASON_CODES.contains("confirmation_required"));
        assertEquals(49, IdentityAgentValues.ErrorCode.ALL.size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void registerListAndRevokeConfirmationKeys() {
        transport.enqueue(200, "{\"success\":true,\"code\":\"identity.agent_confirmation_key.registered\",\"data\":"
                + KEY + "}");
        Map<String, Object> registered = identity.agentConfirmationKeys().register(key());
        assertEquals(KEY_ID, registered.get("id"));
        RecordingTransport.Call register = transport.apiCalls().get(0);
        assertEquals("POST", register.method);
        assertEquals(KEYS, register.url);
        Map<String, Object> body = Json.parseObject(register.body);
        assertEquals(Map.of("type", "account", "id", "customer-test-42"), body.get("subject"));
        assertEquals("Y3JlZC10ZXN0LTAx", body.get("credentialId"));
        assertEquals(jwk(), body.get("publicKey"));
        assertEquals("ES256", body.get("algorithm"));
        assertEquals("shop.example.com", body.get("rpId"));

        transport.enqueue(200, "{\"success\":true,\"data\":[" + KEY + "],\"pageInfo\":{\"hasMore\":true,"
                + "\"nextCursor\":\"cur_test_2\",\"totalCount\":null}}");
        RoutePage page = identity.agentConfirmationKeys().list(IdentityAgentConfirmationKeyFilter
                .create("customer-test-42").status("active").limit(20).cursor("cur_test_1"));
        assertEquals(1, page.items().size());
        assertEquals("cur_test_2", page.nextCursor().orElse(null));
        RecordingTransport.Call list = transport.apiCalls().get(1);
        assertEquals("POST", list.method);
        assertEquals(KEYS + "/query", list.url);
        Map<String, Object> query = Json.parseObject(list.body);
        assertEquals(Map.of("type", "account", "id", "customer-test-42"), query.get("subject"));
        assertEquals("active", query.get("status"));
        assertEquals(20, ((Number) query.get("limit")).intValue());
        assertEquals("cur_test_1", query.get("cursor"));

        transport.enqueue(200, "{\"success\":true,\"data\":" + KEY.replace("\"active\"", "\"revoked\"") + "}");
        Map<String, Object> revoked = identity.agentConfirmationKeys().revoke(KEY_ID);
        assertEquals("revoked", revoked.get("status"));
        RecordingTransport.Call revoke = transport.apiCalls().get(2);
        assertEquals("POST", revoke.method);
        assertEquals(KEYS + "/" + KEY_ID + "/revoke", revoke.url);
    }

    @Test
    void confirmationKeysRefuseWhatTheGatewayRefusesBeforeSending() {
        IdentityAgentConfirmationKeysClient keys = identity.agentConfirmationKeys();
        assertTrue(refused(() -> keys.register(null)).contains("must be an object"));
        assertTrue(refused(() -> keys.register(IdentityAgentConfirmationKeyRequest.create(" ", "Y3JlZA", jwk(),
                "ES256", "shop.example.com"))).contains("subject.id"));
        assertTrue(refused(() -> keys.register(IdentityAgentConfirmationKeyRequest.create("customer-test-42",
                "not base64url!", jwk(), "ES256", "shop.example.com"))).contains("credentialId has an invalid format"));
        assertTrue(refused(() -> keys.register(IdentityAgentConfirmationKeyRequest.create("customer-test-42",
                "A".repeat(1365), jwk(), "ES256", "shop.example.com"))).contains("credentialId is longer than 1364"));
        assertTrue(refused(() -> keys.register(IdentityAgentConfirmationKeyRequest.create("customer-test-42",
                "Y3JlZA", jwk(), "PS256", "shop.example.com"))).contains("algorithm must be one of"));
        assertTrue(refused(() -> keys.register(IdentityAgentConfirmationKeyRequest.create("customer-test-42",
                "Y3JlZA", jwk(), "ES256", "a".repeat(254)))).contains("rpId is longer than 253"));
        assertTrue(refused(() -> keys.register(IdentityAgentConfirmationKeyRequest.create("customer-test-42",
                "Y3JlZA", null, "ES256", "shop.example.com"))).contains("publicKey is required"));
        Map<String, Object> privateKey = jwk();
        privateKey.put("d", "cHJpdmF0ZS1tZW1iZXI");
        String message = refused(() -> keys.register(IdentityAgentConfirmationKeyRequest.create("customer-test-42",
                "Y3JlZA", privateKey, "ES256", "shop.example.com")));
        assertTrue(message.contains("publicKey.d is not accepted"));
        assertFalse(message.contains("cHJpdmF0ZS1tZW1iZXI"));
        Map<String, Object> badType = jwk();
        badType.put("kty", "oct");
        assertTrue(refused(() -> keys.register(IdentityAgentConfirmationKeyRequest.create("customer-test-42",
                "Y3JlZA", badType, "ES256", "shop.example.com"))).contains("publicKey.kty must be one of"));
        Map<String, Object> badCurve = jwk();
        badCurve.put("crv", "P-384");
        assertTrue(refused(() -> keys.register(IdentityAgentConfirmationKeyRequest.create("customer-test-42",
                "Y3JlZA", badCurve, "ES256", "shop.example.com"))).contains("publicKey.crv must be one of"));
        Map<String, Object> longMember = jwk();
        longMember.put("x", "A".repeat(701));
        assertTrue(refused(() -> keys.register(IdentityAgentConfirmationKeyRequest.create("customer-test-42",
                "Y3JlZA", longMember, "ES256", "shop.example.com"))).contains("publicKey.x is longer than 700"));
        Map<String, Object> rsaForEs256 = new LinkedHashMap<>(Map.of("kty", "RSA", "n", "bi1tb2R1bHVz", "e", "AQAB"));
        assertTrue(refused(() -> keys.register(IdentityAgentConfirmationKeyRequest.create("customer-test-42",
                "Y3JlZA", rsaForEs256, "ES256", "shop.example.com"))).contains("publicKey does not match algorithm"));
        Map<String, Object> noY = jwk();
        noY.remove("y");
        assertTrue(refused(() -> keys.register(IdentityAgentConfirmationKeyRequest.create("customer-test-42",
                "Y3JlZA", noY, "ES256", "shop.example.com"))).contains("publicKey.y is required for ES256"));
        Map<String, Object> badUse = jwk();
        badUse.put("use", "enc");
        assertTrue(refused(() -> keys.register(IdentityAgentConfirmationKeyRequest.create("customer-test-42",
                "Y3JlZA", badUse, "ES256", "shop.example.com"))).contains("publicKey.use must be one of"));
        assertTrue(refused(() -> keys.list(null)).contains("must be an object"));
        assertTrue(refused(() -> keys.list(IdentityAgentConfirmationKeyFilter.create("customer-test-42")
                .status("deleted"))).contains("status must be one of"));
        assertTrue(refused(() -> keys.list(IdentityAgentConfirmationKeyFilter.create("customer-test-42").limit(101)))
                .contains("limit must be an integer"));
        assertTrue(refused(() -> keys.list(IdentityAgentConfirmationKeyFilter.create("customer-test-42")
                .cursor("c".repeat(513)))).contains("cursor is longer than 512"));
        assertTrue(refused(() -> keys.revoke("42")).contains("keyId must be a UUID"));
        assertTrue(transport.apiCalls().isEmpty());
    }

    @Test
    @SuppressWarnings("unchecked")
    void aMandateChallengeIsTheCreateBodyAndCreateCarriesTheConfirmation() {
        transport.enqueue(200, "{\"success\":true,\"data\":" + CHALLENGE + "}");
        Map<String, Object> challenge = identity.agentMandates().createConfirmationChallenge(
                mandate().confirmation(assertion()));
        assertEquals(CHALLENGE_ID, challenge.get("challengeId"));
        RecordingTransport.Call first = transport.apiCalls().get(0);
        assertEquals("POST", first.method);
        assertEquals(MANDATES + "/confirmation-challenges", first.url);
        Map<String, Object> challengeBody = Json.parseObject(first.body);
        assertFalse(challengeBody.containsKey("confirmation"));
        assertEquals("0", challengeBody.get("confirmationAbove"));

        transport.enqueue(200, "{\"success\":true,\"data\":{\"id\":\"" + MANDATE_ID + "\",\"status\":\"active\","
                + "\"subject\":{\"type\":\"account\",\"hash\":null},\"subjectErasedAt\":\"2026-12-09T00:00:00.000Z\","
                + "\"userConfirmation\":{\"method\":\"passkey\",\"confirmed\":true,"
                + "\"confirmedAt\":\"2026-12-08T10:01:00.000Z\",\"credentialIdHash\":\"c_0b0b0b\"},\"futureField\":1}}");
        Map<String, Object> created = identity.agentMandates().create(mandate().confirmation(assertion()));
        assertEquals("passkey", ((Map<String, Object>) created.get("userConfirmation")).get("method"));
        assertNull(((Map<String, Object>) created.get("subject")).get("hash"));
        assertEquals(1, ((Number) created.get("futureField")).intValue());
        Map<String, Object> body = Json.parseObject(transport.apiCalls().get(1).body);
        Map<String, Object> expected = new LinkedHashMap<>(challengeBody);
        expected.put("confirmation", Map.of("type", "webauthn", "challengeId", CHALLENGE_ID,
                "credentialId", "Y3JlZC10ZXN0LTAx", "clientDataJSON", "eyJ0eXBlIjoid2ViYXV0aG4uZ2V0In0",
                "authenticatorData", "AAAAAAAAAAAAAAAAAAAA", "signature", "c2lnbmF0dXJlLXRlc3Q"));
        assertEquals(expected, body);
    }

    @Test
    void confirmationRefusesBadShapesNamingTheField() {
        IdentityAgentMandatesClient mandates = identity.agentMandates();
        assertTrue(refused(() -> mandates.create(mandate().confirmation(IdentityAgentConfirmation.webauthn("42",
                "Y3JlZA", "Y2xpZW50", "YXV0aA", "c2ln")))).contains("confirmation.challengeId must be a UUID"));
        assertTrue(refused(() -> mandates.create(mandate().confirmation(IdentityAgentConfirmation.webauthn(
                CHALLENGE_ID, "Y3JlZA==", "Y2xpZW50", "YXV0aA", "c2ln"))))
                .contains("confirmation.credentialId has an invalid format"));
        assertTrue(refused(() -> mandates.create(mandate().confirmation(IdentityAgentConfirmation.webauthn(
                CHALLENGE_ID, "Y3JlZA", "A".repeat(4097), "YXV0aA", "c2ln"))))
                .contains("confirmation.clientDataJSON is longer than 4096"));
        assertTrue(refused(() -> mandates.create(mandate().confirmation(IdentityAgentConfirmation.webauthn(
                CHALLENGE_ID, "Y3JlZA", "Y2xpZW50", "A".repeat(2049), "c2ln"))))
                .contains("confirmation.authenticatorData is longer than 2048"));
        String message = refused(() -> mandates.create(mandate().confirmation(IdentityAgentConfirmation.webauthn(
                CHALLENGE_ID, "Y3JlZA", "Y2xpZW50", "YXV0aA", "sig+value/"))));
        assertTrue(message.contains("confirmation.signature has an invalid format"));
        assertFalse(message.contains("sig+value/"));
        assertTrue(refused(() -> mandates.create(mandate().confirmation(IdentityAgentConfirmation.webauthn(
                CHALLENGE_ID, "Y3JlZA", "Y2xpZW50", "YXV0aA", "A".repeat(1025)))))
                .contains("confirmation.signature is longer than 1024"));
        assertTrue(refused(() -> identity.agents().commitReservation(RESERVATION_ID, IdentityAgentReservationCommit
                .create("commit-test-0001").confirmation(IdentityAgentConfirmation.webauthn(CHALLENGE_ID, null,
                        "Y2xpZW50", "YXV0aA", "c2ln")))).contains("confirmation.credentialId is required"));
        assertTrue(refused(() -> mandates.createConfirmationChallenge(null)).contains("must be an object"));
        assertTrue(transport.apiCalls().isEmpty());
    }

    @Test
    void aReservationChallengeAndACommitWithConfirmation() {
        transport.enqueue(200, "{\"success\":true,\"data\":" + CHALLENGE.replace("mandate_create",
                "reservation_commit") + "}");
        Map<String, Object> challenge = identity.agents().createReservationConfirmationChallenge(RESERVATION_ID);
        assertEquals("reservation_commit", challenge.get("purpose"));
        RecordingTransport.Call first = transport.apiCalls().get(0);
        assertEquals("POST", first.method);
        assertEquals(AGENTS + "/reservations/" + RESERVATION_ID + "/confirmation-challenge", first.url);

        transport.enqueue(200, "{\"success\":true,\"data\":" + STEP + "}");
        Map<String, Object> committed = identity.agents().commitReservation(RESERVATION_ID,
                IdentityAgentReservationCommit.create("commit-test-0001").amount("12500").argumentsDigest(DIGEST)
                        .confirmation(assertion()));
        assertEquals(Boolean.TRUE, committed.get("userConfirmed"));
        Map<String, Object> body = Json.parseObject(transport.apiCalls().get(1).body);
        assertEquals(List.of("amount", "argumentsDigest", "idempotencyKey", "confirmation"),
                List.copyOf(body.keySet()));

        transport.enqueue(200, "{\"success\":true,\"code\":\"identity.agent_mandate.commit_rejected\",\"data\":"
                + STEP.replace("\"outcome\":\"committed\",\"applied\":true", "\"outcome\":\"confirmation_invalid\","
                        + "\"applied\":false,\"confirmationReason\":\"challenge_expired\"").replace(
                                "\"reservationStatus\":\"committed\"", "\"reservationStatus\":\"reserved\"") + "}");
        Map<String, Object> refusedCommit = identity.agents().commitReservation(RESERVATION_ID,
                IdentityAgentReservationCommit.create("commit-test-0002").confirmation(assertion()));
        assertEquals("confirmation_invalid", refusedCommit.get("outcome"));
        assertEquals("challenge_expired", refusedCommit.get("confirmationReason"));

        assertTrue(refused(() -> identity.agents().createReservationConfirmationChallenge("42"))
                .contains("reservationId must be a UUID"));
        assertEquals(3, transport.apiCalls().size());
    }

    @Test
    void listReservationsOfAMandate() {
        String hold = "{\"id\":\"" + RESERVATION_ID + "\",\"status\":\"reserved\",\"releaseReason\":null,"
                + "\"action\":\"transfer.fast\",\"toolName\":\"create_transfer\",\"amount\":\"12500\","
                + "\"currency\":\"TRY\",\"confirmationRequired\":true,\"userConfirmed\":false,"
                + "\"createdAt\":\"2026-12-08T10:00:00.000Z\",\"expiresAt\":\"2026-12-08T10:05:00.000Z\","
                + "\"committedAt\":null,\"releasedAt\":null}";
        transport.enqueue(200, "{\"success\":true,\"data\":[" + hold + "],\"pageInfo\":{\"hasMore\":false,"
                + "\"nextCursor\":null,\"totalCount\":null}}");
        RoutePage page = identity.agentMandates().listReservations(MANDATE_ID,
                IdentityAgentReservationFilter.create().status("reserved").limit(10).cursor("cur_test_1"));
        assertEquals("reserved", page.items().get(0).get("status"));
        RecordingTransport.Call call = transport.apiCalls().get(0);
        assertEquals("GET", call.method);
        assertEquals(MANDATES + "/" + MANDATE_ID + "/reservations?limit=10&cursor=cur_test_1&status=reserved",
                call.url);
        transport.enqueue(200, "{\"success\":true,\"data\":[],\"pageInfo\":{\"hasMore\":false,\"nextCursor\":null}}");
        identity.agentMandates().listReservations(MANDATE_ID);
        assertEquals(MANDATES + "/" + MANDATE_ID + "/reservations", transport.apiCalls().get(1).url);

        assertTrue(refused(() -> identity.agentMandates().listReservations("42")).contains("mandateId must be a UUID"));
        assertTrue(refused(() -> identity.agentMandates().listReservations(MANDATE_ID,
                IdentityAgentReservationFilter.create().status("rejected"))).contains("status must be one of"));
        assertTrue(refused(() -> identity.agentMandates().listReservations(MANDATE_ID,
                IdentityAgentReservationFilter.create().limit(0))).contains("limit must be an integer"));
        assertEquals(2, transport.apiCalls().size());
    }

    @Test
    void listAndGetVerificationsAndThePolicy() {
        String record = "{\"verificationId\":\"" + VERIFICATION_ID + "\",\"classification\":\"verified_agent\","
                + "\"bodyBound\":true,\"bodyDigestAlgorithm\":\"sha-256\",\"recommendation\":{\"decision\":\"deny\","
                + "\"reasonCodes\":[\"mandate_refused\",\"total_limit\"],\"policy\":\"strict\",\"policyVersion\":2,"
                + "\"wouldDecide\":null,\"wouldDecideReasonCodes\":null},\"subjectErased\":false}";
        transport.enqueue(200, "{\"success\":true,\"data\":[" + record + "],\"pageInfo\":{\"hasMore\":true,"
                + "\"nextCursor\":\"cur_test_2\",\"totalCount\":null}}");
        RoutePage page = identity.agents().listVerifications(IdentityAgentVerificationFilter.create().limit(5)
                .classification("verified_agent").mandateId(MANDATE_ID).action("transfer.fast")
                .recommendation("deny").createdFrom(Instant.parse("2026-12-01T00:00:00Z"))
                .createdTo(Instant.parse("2026-12-08T23:59:59Z")));
        assertEquals(VERIFICATION_ID, page.items().get(0).get("verificationId"));
        RecordingTransport.Call list = transport.apiCalls().get(0);
        assertEquals("GET", list.method);
        assertTrue(list.url.startsWith(AGENTS + "/verifications?limit=5&classification=verified_agent&mandateId="
                + MANDATE_ID + "&action=transfer.fast&recommendation=deny&createdFrom="), list.url);
        assertTrue(list.url.contains("2026-12-01T00"), list.url);

        transport.enqueue(200, "{\"success\":true,\"data\":" + record + "}");
        Map<String, Object> one = identity.agents().getVerification(VERIFICATION_ID);
        assertEquals(Boolean.TRUE, one.get("bodyBound"));
        assertEquals(AGENTS + "/verifications/" + VERIFICATION_ID, transport.apiCalls().get(1).url);

        transport.enqueue(200, "{\"success\":true,\"data\":{\"policy\":{\"preset\":\"observe\",\"version\":3,"
                + "\"changedBy\":\"user-test\",\"changedAt\":\"2026-12-08T09:00:00.000Z\"},\"history\":[]}}");
        Map<String, Object> policy = identity.agents().getPolicy();
        assertTrue(policy.containsKey("history"));
        RecordingTransport.Call get = transport.apiCalls().get(2);
        assertEquals("GET", get.method);
        assertEquals(AGENTS + "/policy", get.url);

        IdentityAgentsClient agents = identity.agents();
        assertTrue(refused(() -> agents.getVerification("agv_XYZ")).contains("verificationId has an invalid format"));
        assertTrue(refused(() -> agents.listVerifications(IdentityAgentVerificationFilter.create()
                .classification("human"))).contains("classification must be one of"));
        assertTrue(refused(() -> agents.listVerifications(IdentityAgentVerificationFilter.create()
                .recommendation("review"))).contains("recommendation must be one of"));
        assertTrue(refused(() -> agents.listVerifications(IdentityAgentVerificationFilter.create().mandateId("42")))
                .contains("mandateId must be a UUID"));
        assertTrue(refused(() -> agents.listVerifications(IdentityAgentVerificationFilter.create().action("Transfer")))
                .contains("action has an invalid format"));
        assertTrue(refused(() -> agents.listVerifications(IdentityAgentVerificationFilter.create().limit(101)))
                .contains("limit must be an integer"));
        assertTrue(refused(() -> agents.listVerifications(IdentityAgentVerificationFilter.create()
                .createdFrom(Instant.parse("2026-12-08T00:00:00Z")).createdTo(Instant.parse("2026-12-01T00:00:00Z"))))
                .contains("createdFrom cannot be after createdTo"));
        assertEquals(3, transport.apiCalls().size());
    }

    @Test
    void notFoundIsAnApiErrorWhetherTheStatusIs404OrTheEnvelopeSaysSo() {
        Map<String, Supplier<Object>> calls = new LinkedHashMap<>();
        calls.put(IdentityAgentValues.ErrorCode.CONFIRMATION_KEY_NOT_FOUND,
                () -> identity.agentConfirmationKeys().revoke(KEY_ID));
        calls.put(IdentityAgentValues.ErrorCode.MANDATE_NOT_FOUND,
                () -> identity.agentMandates().listReservations(MANDATE_ID));
        calls.put(IdentityAgentValues.ErrorCode.RESERVATION_NOT_FOUND,
                () -> identity.agents().createReservationConfirmationChallenge(RESERVATION_ID));
        calls.put(IdentityAgentValues.ErrorCode.VERIFICATION_NOT_FOUND,
                () -> identity.agents().getVerification(VERIFICATION_ID));
        for (Map.Entry<String, Supplier<Object>> call : calls.entrySet()) {
            String notFound = "{\"success\":false,\"code\":\"" + call.getKey() + "\",\"message\":\"Not found.\","
                    + "\"meta\":{\"statusCode\":404}}";
            transport.enqueue(404, notFound);
            LunixiApiException error = assertThrows(LunixiApiException.class, call.getValue()::get);
            assertEquals(404, error.statusCode());
            assertEquals(call.getKey(), error.code().orElse(null));
            transport.enqueue(200, notFound);
            LunixiApiException tolerated = assertThrows(LunixiApiException.class, call.getValue()::get);
            assertEquals(404, tolerated.statusCode());
            assertEquals(call.getKey(), tolerated.code().orElse(null));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void verifySendsTheBodyDigestsAndPassesTheNewAnswerFieldsThrough() {
        String answer = "{\"verificationId\":\"" + VERIFICATION_ID + "\",\"snapshotId\":\"idsnp_test\","
                + "\"surface\":\"mcp\",\"agent\":{\"classification\":\"verified_agent\"},\"bodyBound\":true,"
                + "\"bodyDigestAlgorithm\":\"sha-256\",\"recommendation\":{\"decision\":\"require_confirmation\","
                + "\"reasonCodes\":[\"confirmation_required\"],\"policy\":\"balanced\",\"policyVersion\":1},"
                + "\"futureBlock\":{\"nested\":[1,2]},\"replayed\":false}";
        transport.enqueue(200, "{\"success\":true,\"data\":" + answer + "}");
        String digest = IdentityAgentsClient.contentDigest("{\"hello\":\"world\"}");
        Map<String, Object> result = identity.agents().verify(IdentityAgentVerifyRequest.create("mcp", "agk_test-0003")
                .httpSignature(IdentityAgentHttpSignature.of("POST", "shop.example.com", "/mcp")
                        .signature("sig1=:ZmFrZQ==:").signatureInput("sig1=(\"@method\" \"content-digest\")")
                        .contentDigest(digest).bodyDigest(digest)));
        assertEquals(Boolean.TRUE, result.get("bodyBound"));
        assertEquals("sha-256", result.get("bodyDigestAlgorithm"));
        assertEquals("require_confirmation", ((Map<String, Object>) result.get("recommendation")).get("decision"));
        assertEquals(2, ((List<Object>) ((Map<String, Object>) result.get("futureBlock")).get("nested")).size());
        Map<String, Object> httpSignature = (Map<String, Object>) ((Map<String, Object>) Json.parseObject(
                transport.onlyApiCall().body).get("agentProof")).get("httpSignature");
        assertEquals(digest, httpSignature.get("contentDigest"));
        assertEquals(digest, httpSignature.get("bodyDigest"));
    }

    @Test
    void verifyRefusesBadBodyDigestsNamingTheField() {
        IdentityAgentsClient agents = identity.agents();
        String sha1 = "sha=:ZmFrZQ==:";
        String message = refused(() -> agents.verify(IdentityAgentVerifyRequest.create("mcp", "agk_test-0004")
                .httpSignature(IdentityAgentHttpSignature.of("POST", "shop.example.com", "/mcp").bodyDigest(sha1))));
        assertTrue(message.contains("agentProof.httpSignature.bodyDigest has an invalid format"));
        assertFalse(message.contains(sha1));
        assertTrue(refused(() -> agents.verify(IdentityAgentVerifyRequest.create("mcp", "agk_test-0004")
                .httpSignature(IdentityAgentHttpSignature.of("POST", "shop.example.com", "/mcp")
                        .bodyDigest("sha-256=:" + "A".repeat(160) + ":"))))
                .contains("agentProof.httpSignature.bodyDigest is longer than 160"));
        assertTrue(refused(() -> agents.verify(IdentityAgentVerifyRequest.create("mcp", "agk_test-0004")
                .httpSignature(IdentityAgentHttpSignature.of("POST", "shop.example.com", "/mcp")
                        .bodyDigest("sha-256=:k6I5cakU5erL8KjSUVTNownDwccvu5kU1Hxg88toFYg:extra"))))
                .contains("bodyDigest has an invalid format"));
        assertTrue(refused(() -> agents.verify(IdentityAgentVerifyRequest.create("mcp", "agk_test-0004")
                .httpSignature(IdentityAgentHttpSignature.of("POST", "shop.example.com", "/mcp")
                        .contentDigest("c".repeat(8193))))).contains("agentProof.httpSignature.contentDigest is longer"));
        assertTrue(transport.apiCalls().isEmpty());
    }

    @Test
    void contentDigestIsSha256OverTheBodyBytesInStandardBase64() {
        assertEquals("sha-256=:47DEQpj8HBSa+/TImW+5JCeuQeRkm5NMpJWZG3hSuFU=:", IdentityAgentsClient.contentDigest(""));
        assertEquals("sha-256=:47DEQpj8HBSa+/TImW+5JCeuQeRkm5NMpJWZG3hSuFU=:",
                IdentityAgentsClient.contentDigest(new byte[0]));
        assertEquals("sha-256=:k6I5cakU5erL8KjSUVTNownDwccvu5kU1Hxg88toFYg=:",
                IdentityAgentsClient.contentDigest("{\"hello\":\"world\"}"));
        assertEquals(IdentityAgentsClient.contentDigest("{\"hello\":\"world\"}"),
                IdentityAgentsClient.contentDigest("{\"hello\":\"world\"}".getBytes(StandardCharsets.UTF_8)));
        assertEquals(IdentityAgentsClient.contentDigest("ğ"),
                IdentityAgentsClient.contentDigest(new byte[] {(byte) 0xc4, (byte) 0x9f}));
        assertThrows(ConfigurationException.class, () -> IdentityAgentsClient.contentDigest((String) null));
        assertThrows(ConfigurationException.class, () -> IdentityAgentsClient.contentDigest((byte[]) null));
    }

    @Test
    @SuppressWarnings("unchecked")
    void confirmReservationRecordsTheAssertionAndTheHoldStaysOpen() {
        assertEquals("/api/v1/identity/agents/reservations/:reservationId/confirm",
                IdentityRoutes.route("confirmAgentReservation").path());
        assertEquals("POST", IdentityRoutes.route("confirmAgentReservation").method());
        assertEquals(List.of("confirmation", "idempotencyKey"), IdentityRoutes.route("confirmAgentReservation")
                .required());
        assertEquals(List.of("confirmation", "idempotencyKey"), IdentityRoutes.AGENT_RESERVATION_CONFIRM_FIELDS);
        List<String> names = List.copyOf(IdentityRoutes.ROUTES.keySet());
        assertEquals(names.indexOf("commitAgentReservation") + 1, names.indexOf("confirmAgentReservation"));
        assertEquals(names.indexOf("confirmAgentReservation") + 1, names.indexOf("releaseAgentReservation"));
        List<String> outcomes = IdentityAgentValues.RESERVATION_OUTCOMES;
        assertEquals("confirmed", outcomes.get(9));

        String confirmed = STEP.replace("\"outcome\":\"committed\",\"applied\":true",
                "\"outcome\":\"confirmed\",\"applied\":true").replace("\"reservationStatus\":\"committed\"",
                "\"reservationStatus\":\"reserved\"").replace("\"userConfirmed\":true}",
                "\"userConfirmed\":true,\"futureField\":{\"x\":1}}");
        transport.enqueue(200, "{\"success\":true,\"data\":" + confirmed + "}");
        transport.enqueue(200, "{\"success\":true,\"data\":" + confirmed.replace("\"applied\":true",
                "\"applied\":false") + "}");
        Map<String, Object> first = identity.agents().confirmReservation(RESERVATION_ID, "confirm-test-0001",
                assertion());
        assertEquals("confirmed", first.get("outcome"));
        assertEquals("reserved", first.get("reservationStatus"));
        assertEquals(Boolean.TRUE, first.get("userConfirmed"));
        assertEquals(1, ((Number) ((Map<String, Object>) first.get("futureField")).get("x")).intValue());
        Map<String, Object> again = identity.agents().confirmReservation(RESERVATION_ID, "confirm-test-0002",
                assertion());
        assertEquals("confirmed", again.get("outcome"));
        assertEquals(Boolean.FALSE, again.get("applied"));

        RecordingTransport.Call call = transport.apiCalls().get(0);
        assertEquals("POST", call.method);
        assertEquals(AGENTS + "/reservations/" + RESERVATION_ID + "/confirm", call.url);
        assertNull(call.headers.get("Idempotency-Key"));
        Map<String, Object> body = Json.parseObject(call.body);
        assertEquals(List.of("confirmation", "idempotencyKey"), List.copyOf(body.keySet()));
        assertEquals("confirm-test-0001", body.get("idempotencyKey"));
        assertEquals("webauthn", ((Map<String, Object>) body.get("confirmation")).get("type"));
    }

    @Test
    void confirmReservationRefusesBadInputNamingTheField() {
        IdentityAgentsClient agents = identity.agents();
        assertTrue(refused(() -> agents.confirmReservation("42", "confirm-test-0001", assertion()))
                .contains("reservationId must be a UUID"));
        assertTrue(refused(() -> agents.confirmReservation(RESERVATION_ID, "confirm-test-0001", null))
                .contains("confirmation is required"));
        assertTrue(refused(() -> agents.confirmReservation(RESERVATION_ID, null, assertion()))
                .contains("idempotencyKey is required"));
        assertTrue(refused(() -> agents.confirmReservation(RESERVATION_ID, "short", assertion()))
                .contains("idempotencyKey has an invalid format"));
        String message = refused(() -> agents.confirmReservation(RESERVATION_ID, "confirm-test-0001",
                IdentityAgentConfirmation.webauthn(CHALLENGE_ID, "Y3JlZA", "Y2xpZW50", "YXV0aA", "sig+value/")));
        assertTrue(message.contains("confirmation.signature has an invalid format"));
        assertFalse(message.contains("sig+value/"));
        assertTrue(refused(() -> agents.confirmReservation(RESERVATION_ID, "confirm-test-0001",
                IdentityAgentConfirmation.webauthn("42", "Y3JlZA", "Y2xpZW50", "YXV0aA", "c2ln")))
                .contains("confirmation.challengeId must be a UUID"));
        assertTrue(transport.apiCalls().isEmpty());
    }

    @Test
    void confirmReservationNotFoundIsAnApiErrorWhetherTheStatusIs404OrTheEnvelopeSaysSo() {
        String notFound = "{\"success\":false,\"code\":\"identity.agent_mandate.reservation_not_found\","
                + "\"message\":\"Not found.\",\"meta\":{\"statusCode\":404}}";
        for (int status : new int[] {404, 200}) {
            transport.enqueue(status, notFound);
            LunixiApiException error = assertThrows(LunixiApiException.class,
                    () -> identity.agents().confirmReservation(RESERVATION_ID, "confirm-test-0001", assertion()));
            assertEquals(404, error.statusCode());
            assertEquals(IdentityAgentValues.ErrorCode.RESERVATION_NOT_FOUND, error.code().orElse(null));
        }
    }
}
