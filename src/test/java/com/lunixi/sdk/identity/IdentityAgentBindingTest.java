package com.lunixi.sdk.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.lunixi.sdk.LunixiClient;
import com.lunixi.sdk.LunixiConfig;
import com.lunixi.sdk.auth.Ed25519KeyPair;
import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.exception.LunixiApiException;
import com.lunixi.sdk.http.Route;
import com.lunixi.sdk.json.Json;
import com.lunixi.sdk.support.RecordingTransport;

/**
 * Mandate integrity, commit binding fields, the confirmation statement and the transaction receipt (P16 / P17).
 * Contract source: api-gateway {@code dtos/create-agent-mandate.dto.ts}, {@code dtos/agent-mandate-reservation.dto.ts},
 * {@code identity-agent.controller.ts} and identity-service {@code agent-confirmation.policy.ts}
 * ({@code buildConfirmationContext}, {@code confirmationContextDigest}, {@code deriveConfirmationChallenge},
 * {@code parseRecipientDisplay}). Every id, key, digest and recipient here is made up.
 */
class IdentityAgentBindingTest {

    static final String GATEWAY = "https://gateway.invalid";
    static final String AGENTS = GATEWAY + "/api/v1/identity/agents";
    static final String MANDATE_ID = "3b2e8f4a-1c5d-4e7f-9a0b-c1d2e3f4a5b6";
    static final String RESERVATION_ID = "7c9e6679-7425-40de-944b-e07fc1f90ae7";
    static final String CHALLENGE_ID = "9a8b7c6d-5e4f-4a3b-8c2d-1e0f9a8b7c6d";

    /**
     * Computed with a throw-away copy of the backend's {@code canonicalJson} / {@code confirmationContextDigest} /
     * {@code deriveConfirmationChallenge}: name, serverNonce, context, contextDigest, challenge.
     */
    static final String[][] CASES = {
        {"transfer with recipient", "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8",
            "{\"typ\":\"agent_confirmation_context\",\"v\":1,\"mandateId\":\"3f1c2a7e-0b4d-4e8a-9c21-5d6e7f8a9b01\","
                + "\"reservationId\":\"7a2b9c4d-1e3f-4a5b-8c6d-0e1f2a3b4c5d\",\"action\":\"transfer.fast\","
                + "\"amount\":\"12500\",\"currency\":\"TRY\","
                + "\"recipientHash\":\"a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8f90\","
                + "\"argumentsDigest\":\"sha256:9f2c0a7e5b1d4c3a8e6f0b2d4a6c8e0f1a3b5c7d9e1f3a5b7c9d1e3f5a7b9c1d\","
                + "\"agentIssuerId\":\"agent.example.com\",\"agentKeyId\":\"agent-key-2026-01\","
                + "\"expiresAt\":\"2026-12-08T10:05:00.000Z\"}",
            "27af6174e22939b98abb0f4f21e974c9d0fde7d0cdb1c2e91611038e575a56c0",
            "9sfNyAp2QghhByu6twblVE2W3RYCHWX2ak7NwwZxg3g"},
        {"action without amount or recipient", "__________________________________________8",
            "{\"typ\":\"agent_confirmation_context\",\"v\":1,\"mandateId\":\"5e4d3c2b-1a09-4f8e-8d7c-6b5a4f3e2d1c\","
                + "\"reservationId\":\"0c9d8e7f-6a5b-4c3d-9e2f-1a0b9c8d7e6f\",\"action\":\"account.balance_read\","
                + "\"amount\":null,\"currency\":null,\"argumentsDigest\":null,"
                + "\"agentIssuerId\":\"assistant.example.org\",\"agentKeyId\":null,"
                + "\"expiresAt\":\"2026-12-08T09:00:30.250Z\"}",
            "af96debbcd57b5fed51ae9e23680857227f73193bd6eba674e025efd039ad327",
            "NcwtoU1OVV_2o66LVAf9ylMP7OB1PmkZbdHfM600X60"},
    };

    static final List<String> SHARED_VECTOR_PATHS = List.of(
            "src/test/resources/identity-confirmation-challenge.json",
            "../contracts/vectors/identity-confirmation-challenge.json");

    RecordingTransport transport;
    IdentityClient identity;

    @BeforeEach
    void setUp() {
        transport = new RecordingTransport("/api/v1/auth/token", "fixture-only");
        identity = LunixiClient.create(LunixiConfig.builder().baseUrl(GATEWAY).keyId("test-key")
                .privateKey(Ed25519KeyPair.generate().privateKeyPem()).transport(transport).maxRetries(0).build())
                .identity();
    }

    static String answer(String challenge, String serverNonce, String contextDigest, String context) {
        return "{\"challengeId\":\"" + CHALLENGE_ID + "\",\"challenge\":\"" + challenge + "\","
                + "\"purpose\":\"reservation_commit\",\"expiresAt\":\"2026-12-08T10:05:00.000Z\","
                + "\"serverNonce\":\"" + serverNonce + "\",\"contextDigest\":\"" + contextDigest + "\","
                + "\"context\":" + context + ",\"statement\":{\"action\":\"transfer.fast\",\"amount\":\"12500\","
                + "\"currency\":\"TRY\",\"recipient\":\"TR** **** **** **** **** **26\","
                + "\"agentPublisher\":\"agent.example.com\"}}";
    }

    static boolean verifies(String json) {
        return IdentityAgentsClient.verifyConfirmationChallenge(Json.parseObject(json));
    }

    static String refused(Runnable call) {
        return assertThrows(ConfigurationException.class, call::run).getMessage();
    }

    @Test
    void derivedChallengesVerify() {
        for (String[] row : CASES) {
            assertTrue(verifies(answer(row[4], row[1], row[3], row[2])), row[0]);
        }
        String[] first = CASES[0];
        Map<String, String> tampered = new LinkedHashMap<>();
        tampered.put("amount changed", answer(first[4], first[1], first[3],
                first[2].replace("\"12500\"", "\"12501\"")));
        tampered.put("recipient hash dropped", answer(first[4], first[1], first[3], first[2].replace(
                "\"recipientHash\":\"a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8f90\",", "")));
        tampered.put("other nonce", answer(first[4], CASES[1][1], first[3], first[2]));
        tampered.put("other challenge", answer(CASES[1][4], first[1], first[3], first[2]));
        tampered.put("upper-case digest", answer(first[4], first[1], first[3].toUpperCase(), first[2]));
        tampered.put("padded nonce", answer(first[4], first[1] + "=", first[3], first[2]));
        tampered.put("short nonce", answer(first[4], "AAECAwQFBgcICQoLDA0ODw", first[3], first[2]));
        tampered.put("context not an object", answer(first[4], first[1], first[3], "\"context\""));
        tampered.put("context version 2", answer(first[4], first[1], first[3], first[2].replace("\"v\":1", "\"v\":2")));
        tampered.put("context version text", answer(first[4], first[1], first[3],
                first[2].replace("\"v\":1", "\"v\":\"1\"")));
        tampered.put("number member", answer(first[4], first[1], first[3],
                first[2].replace("\"amount\":\"12500\"", "\"amount\":12500")));
        tampered.put("null context digest", "{\"challenge\":\"" + first[4] + "\",\"serverNonce\":\"" + first[1]
                + "\",\"contextDigest\":null,\"context\":" + first[2] + "}");
        tampered.put("mandate challenge", "{\"challengeId\":\"" + CHALLENGE_ID + "\",\"challenge\":\"Y2hhbGxlbmdl\","
                + "\"purpose\":\"mandate_create\",\"expiresAt\":\"2026-12-08T10:05:00.000Z\"}");
        for (Map.Entry<String, String> row : tampered.entrySet()) {
            assertFalse(verifies(row.getValue()), row.getKey());
        }
        assertThrows(ConfigurationException.class, () -> IdentityAgentsClient.verifyConfirmationChallenge(null));
        assertTrue(verifies("{\"challenge\":\"" + first[4] + "\",\"serverNonce\":\"" + first[1] + "\",\"context\":"
                + first[2] + "}"), "contextDigest is optional");
        for (String[] row : CASES) {
            assertEquals(row[3], IdentityAgentsClient.confirmationContextDigest(Json.parseObject(row[2])), row[0]);
            assertEquals(row[4], IdentityAgentsClient.deriveConfirmationChallenge(row[1], row[3]), row[0]);
        }
        assertThrows(ConfigurationException.class, () -> IdentityAgentsClient.confirmationContextDigest(null));
        assertThrows(ConfigurationException.class,
                () -> IdentityAgentsClient.deriveConfirmationChallenge(first[1].substring(1), first[3]));
        assertThrows(ConfigurationException.class,
                () -> IdentityAgentsClient.deriveConfirmationChallenge(first[1], first[3].toUpperCase()));
        String reordered = first[2].replace("{\"typ\":\"agent_confirmation_context\",\"v\":1,",
                "{ \"v\": 1, \"typ\": \"agent_confirmation_context\", ");
        assertTrue(verifies(answer(first[4], first[1], first[3], reordered)), "member order and spaces do not matter");
    }

    @Test
    @SuppressWarnings("unchecked")
    void everySharedVectorVerifiesAndEveryRejectedAnswerDoesNot() throws IOException {
        Path found = SHARED_VECTOR_PATHS.stream().map(Path::of).filter(Files::isRegularFile).findFirst().orElse(null);
        assertTrue(found != null, "identity-confirmation-challenge.json not found in " + SHARED_VECTOR_PATHS);
        Map<String, Object> suite = Json.parseObject(Files.readString(found, StandardCharsets.UTF_8));
        List<Object> vectors = (List<Object>) suite.get("vectors");
        List<Object> rejected = (List<Object>) suite.get("rejected");
        assertTrue(vectors.size() >= 3 && rejected.size() >= 3);
        for (Object entry : vectors) {
            Map<String, Object> vector = (Map<String, Object>) entry;
            String name = String.valueOf(vector.get("name"));
            Map<String, Object> context = (Map<String, Object>) vector.get("context");
            assertEquals(vector.get("canonical"), AgentArgumentsDigest.canonical(context), name);
            assertEquals(vector.get("contextDigest"), IdentityAgentsClient.confirmationContextDigest(context), name);
            assertEquals(vector.get("challenge"), IdentityAgentsClient.deriveConfirmationChallenge(
                    (String) vector.get("serverNonce"), (String) vector.get("contextDigest")), name);
            assertTrue(IdentityAgentsClient.verifyConfirmationChallenge(vector), name);
            Map<String, Object> withoutDigest = new LinkedHashMap<>(vector);
            withoutDigest.remove("contextDigest");
            assertTrue(IdentityAgentsClient.verifyConfirmationChallenge(withoutDigest),
                    name + " without contextDigest");
        }
        for (Object entry : rejected) {
            Map<String, Object> answer = (Map<String, Object>) entry;
            assertFalse(IdentityAgentsClient.verifyConfirmationChallenge(answer), String.valueOf(answer.get("name")));
        }
    }

    @Test
    void aChallengeWithRecipientDisplayCarriesTheStatement() {
        String[] first = CASES[0];
        transport.enqueue(200, "{\"success\":true,\"data\":" + answer(first[4], first[1], first[3], first[2]) + "}");
        Map<String, Object> challenge = identity.agents().createReservationConfirmationChallenge(RESERVATION_ID,
                " TR** **** **** **** **** **26 ");
        assertTrue(IdentityAgentsClient.verifyConfirmationChallenge(challenge));
        @SuppressWarnings("unchecked")
        Map<String, Object> statement = (Map<String, Object>) challenge.get("statement");
        assertEquals("TR** **** **** **** **** **26", statement.get("recipient"));
        RecordingTransport.Call sent = transport.apiCalls().get(0);
        assertEquals(AGENTS + "/reservations/" + RESERVATION_ID + "/confirmation-challenge", sent.url);
        assertEquals(Map.of("recipientDisplay", " TR** **** **** **** **** **26 "), Json.parseObject(sent.body));

        transport.enqueue(200, "{\"success\":true,\"data\":" + answer(first[4], first[1], first[3], first[2]) + "}");
        identity.agents().createReservationConfirmationChallenge(RESERVATION_ID);
        String noBody = transport.apiCalls().get(1).body;
        assertTrue(noBody == null || noBody.isEmpty(), "no recipient sends no body");

        Map<String, String> bad = new LinkedHashMap<>();
        bad.put(" \t ", "recipientDisplay must be 1 to 128 characters.");
        bad.put("", "recipientDisplay must be 1 to 128 characters.");
        bad.put("*".repeat(129), "recipientDisplay must be 1 to 128 characters.");
        bad.put(" " + "*".repeat(128), "recipientDisplay must be 1 to 128 characters.");
        bad.put("A***\u0007Y****", "recipientDisplay has an invalid format.");
        bad.put("A***\u2028Y****", "recipientDisplay has an invalid format.");
        bad.put("TR33 0006 1005 1978 6457 8413 26", "recipientDisplay must be masked: at most 6 digits.");
        bad.put("**** **** \u0661\u0662\u0663\u0664\u0665\u0666\u0667",
                "recipientDisplay must be masked: at most 6 digits.");
        for (Map.Entry<String, String> row : bad.entrySet()) {
            String message = refused(() -> identity.agents().createReservationConfirmationChallenge(RESERVATION_ID,
                    row.getKey()));
            assertEquals(row.getValue(), message);
            assertFalse(message.contains("TR33"));
        }
        assertEquals(2, transport.apiCalls().size());
        assertEquals("\u00e9".repeat(128), AgentRequest.challengeBody("\u00e9".repeat(128)).get("recipientDisplay"));
        assertThrows(ConfigurationException.class, () -> AgentRequest.challengeBody("ab" + "😀".repeat(64)));
    }

    @Test
    void aCommitCarriesTheBindingFields() {
        transport.enqueue(200, "{\"success\":true,\"data\":{\"mandateId\":\"" + MANDATE_ID + "\",\"reservationId\":\""
                + RESERVATION_ID + "\",\"outcome\":\"recipient_mismatch\",\"applied\":false,\"replayed\":false,"
                + "\"reservationStatus\":\"reserved\",\"status\":\"active\",\"consumedTotal\":\"0\","
                + "\"consumedCount\":0,\"availableTotal\":\"200000\",\"userConfirmed\":true}}");
        Map<String, Object> step = identity.agents().commitReservation(RESERVATION_ID,
                IdentityAgentReservationCommit.create("commit-test-0201").amount("12500").currency("TRY")
                        .action("transfer.fast").recipientRef("beneficiary-42").agentKeyId("agent-key-2026-01"));
        assertEquals("recipient_mismatch", step.get("outcome"));
        Map<String, Object> body = Json.parseObject(transport.apiCalls().get(0).body);
        assertEquals(List.of("amount", "idempotencyKey", "currency", "action", "recipientRef", "agentKeyId"),
                List.copyOf(body.keySet()));
        assertEquals("beneficiary-42", body.get("recipientRef"));

        Map<String, IdentityAgentReservationCommit> bad = new LinkedHashMap<>();
        bad.put("currency has an invalid format", IdentityAgentReservationCommit.create("commit-test-0202")
                .currency("try"));
        bad.put("action has an invalid format", IdentityAgentReservationCommit.create("commit-test-0202")
                .action("Transfer.Fast"));
        bad.put("recipientRef has an invalid format", IdentityAgentReservationCommit.create("commit-test-0202")
                .recipientRef(" beneficiary-42"));
        bad.put("recipientRef is longer than 256", IdentityAgentReservationCommit.create("commit-test-0202")
                .recipientRef("r".repeat(257)));
        bad.put("agentKeyId has an invalid format", IdentityAgentReservationCommit.create("commit-test-0202")
                .agentKeyId("agent key"));
        for (Map.Entry<String, IdentityAgentReservationCommit> row : bad.entrySet()) {
            String message = refused(() -> identity.agents().commitReservation(RESERVATION_ID, row.getValue()));
            assertTrue(message.contains(row.getKey()), message);
            assertFalse(message.contains("beneficiary"));
        }
        assertEquals(1, transport.apiCalls().size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void aMandateCarriesIntegrity() {
        transport.enqueue(200, "{\"success\":true,\"data\":{\"id\":\"" + MANDATE_ID + "\",\"status\":\"active\","
                + "\"integrity\":{\"requireBodyBound\":true},\"actions\":[{\"code\":\"transfer.fast\","
                + "\"requireBodyBound\":false}]}}");
        Map<String, Object> mandate = identity.agentMandates().create(IdentityAgentMandateRequest
                .create("customer-test-42", "agent.example").limits("50000", "200000", "TRY")
                .validUntil(Instant.parse("2027-01-08T00:00:00Z")).integrity(true)
                .actions(List.of(IdentityAgentMandateAction.create("transfer.fast").requireBodyBound(false),
                        IdentityAgentMandateAction.create("payment.card").requireBodyBound(true),
                        IdentityAgentMandateAction.create("account.balance_read"))));
        assertEquals(Map.of("requireBodyBound", true), mandate.get("integrity"));
        Map<String, Object> body = Json.parseObject(transport.apiCalls().get(0).body);
        assertEquals(Map.of("requireBodyBound", true), body.get("integrity"));
        List<Map<String, Object>> actions = (List<Map<String, Object>>) body.get("actions");
        assertEquals(Boolean.FALSE, actions.get(0).get("requireBodyBound"));
        assertEquals(Boolean.TRUE, actions.get(1).get("requireBodyBound"));
        assertNull(actions.get(2).get("requireBodyBound"));
        assertTrue(List.copyOf(body.keySet()).indexOf("integrity") > List.copyOf(body.keySet()).indexOf("actions"));

        transport.enqueue(200, "{\"success\":true,\"data\":{\"id\":\"" + MANDATE_ID + "\"}}");
        identity.agentMandates().create(IdentityAgentMandateRequest.create("customer-test-42", "agent.example")
                .limits("50000", "200000", "TRY").validUntil(Instant.parse("2027-01-08T00:00:00Z")));
        assertFalse(Json.parseObject(transport.apiCalls().get(1).body).containsKey("integrity"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void theReceiptOfACommittedHold() {
        String receipt = "{\"reservationId\":\"" + RESERVATION_ID + "\",\"mandateId\":\"" + MANDATE_ID + "\","
                + "\"receipt\":{\"typ\":\"agent_transaction_receipt\",\"v\":1,\"merchantId\":\"merchant-test-1\","
                + "\"agentVerification\":{\"verificationId\":\"agv_0123456789abcdef0123456789abcdef\","
                + "\"bodyBound\":true},\"confirmation\":null,\"committedAt\":\"2026-12-08T10:02:00.000Z\"},"
                + "\"receiptDigest\":\"" + "ef".repeat(32) + "\",\"signingAlg\":\"ES256\",\"verifiable\":true,"
                + "\"receiptJws\":\"eyJhbGciOiJFUzI1NiJ9.e30.c2ln\",\"signingKid\":\"kid-es-1\","
                + "\"createdAt\":\"2026-12-08T10:02:00.000Z\"}";
        transport.enqueue(200, "{\"success\":true,\"data\":" + receipt + "}");
        Map<String, Object> view = identity.agents().getReservationReceipt(" " + RESERVATION_ID + " ");
        assertEquals(Boolean.TRUE, view.get("verifiable"));
        assertEquals(Boolean.TRUE, ((Map<String, Object>) ((Map<String, Object>) view.get("receipt"))
                .get("agentVerification")).get("bodyBound"));
        RecordingTransport.Call sent = transport.apiCalls().get(0);
        assertEquals("GET", sent.method);
        assertEquals(AGENTS + "/reservations/" + RESERVATION_ID + "/receipt", sent.url);

        for (String code : List.of(IdentityAgentValues.ErrorCode.RECEIPT_NOT_FOUND,
                IdentityAgentValues.ErrorCode.RESERVATION_NOT_FOUND)) {
            transport.enqueue(404, "{\"success\":false,\"code\":\"" + code + "\",\"message\":\"Not found.\"}");
            LunixiApiException error = assertThrows(LunixiApiException.class,
                    () -> identity.agents().getReservationReceipt(RESERVATION_ID));
            assertEquals(404, error.statusCode());
            assertEquals(code, error.code().orElse(null));
        }
        assertTrue(refused(() -> identity.agents().getReservationReceipt("42")).contains("reservationId"));
    }

    @Test
    void theNewValuesAndRoutes() {
        Route receipt = IdentityRoutes.route("getAgentReservationReceipt");
        assertEquals("GET", receipt.method());
        assertEquals("/api/v1/identity/agents/reservations/:reservationId/receipt", receipt.path());
        assertTrue(IdentityRoutes.route("createAgentReservationConfirmationChallenge").optionalBody());
        List<String> reasons = IdentityAgentValues.MANDATE_REASON_CODES;
        List<String> recommendation = IdentityAgentValues.RECOMMENDATION_REASON_CODES;
        List<String> outcomes = IdentityAgentValues.RESERVATION_OUTCOMES;
        assertEquals("body_not_bound", reasons.get(26));
        assertEquals("body_not_bound", recommendation.get(7));
        assertEquals(List.of("currency_mismatch", "action_mismatch", "recipient_mismatch", "agent_key_mismatch"),
                outcomes.subList(10, 14));
        List<String> commit = IdentityRoutes.AGENT_RESERVATION_COMMIT_FIELDS;
        assertEquals(List.of("currency", "action", "recipientRef", "agentKeyId"),
                commit.subList(commit.size() - 4, commit.size()));
        assertEquals(List.of("recipientDisplay"), IdentityRoutes.AGENT_RESERVATION_CHALLENGE_FIELDS);
        assertEquals(List.of("requireBodyBound"), IdentityRoutes.AGENT_MANDATE_INTEGRITY_FIELDS);
    }
}
