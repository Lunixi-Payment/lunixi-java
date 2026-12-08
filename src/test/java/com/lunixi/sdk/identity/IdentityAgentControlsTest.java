package com.lunixi.sdk.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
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
 * Agent controls: emergency stop and bulk revoke (P18), delegation chains (P20), trust layers and history (P19),
 * endpoint domains (K11), the shared publisher directory (P21) and mandates that move no money. Contract source:
 * api-gateway {@code identity-agent-mandate.controller.ts} ({@code revoke-all}, {@code :id/chain},
 * {@code :id/delegations}), {@code identity-agent.controller.ts} ({@code policy/emergency-stop},
 * {@code issuers/:issuerId/history}, {@code endpoint-domains}, {@code publisher-directory}),
 * {@code dtos/create-agent-mandate.dto.ts}, {@code agent-policy.dto.ts}, {@code agent-registry.dto.ts},
 * {@code verify-agent.dto.ts} ({@code include}); identity-service {@code agent-endpoint-domain.policy.ts}. Every id,
 * reference and domain here is made up.
 */
class IdentityAgentControlsTest {

    static final String GATEWAY = "https://gateway.invalid";
    static final String AGENTS = GATEWAY + "/api/v1/identity/agents";
    static final String MANDATES = GATEWAY + "/api/v1/identity/agent-mandates";
    static final String MANDATE_ID = "3b2e8f4a-1c5d-4e7f-9a0b-c1d2e3f4a5b6";
    static final String CHILD_ID = "9a8b7c6d-5e4f-4a3b-8c2d-1e0f9a8b7c6d";
    static final String DOMAIN_ID = "1f2e3d4c-5b6a-4978-8a9b-0c1d2e3f4a5b";

    RecordingTransport transport;
    IdentityClient identity;

    @BeforeEach
    void setUp() {
        transport = new RecordingTransport("/api/v1/auth/token", "fixture-only");
        identity = LunixiClient.create(LunixiConfig.builder().baseUrl(GATEWAY).keyId("test-key")
                .privateKey(Ed25519KeyPair.generate().privateKeyPem()).transport(transport).maxRetries(0).build())
                .identity();
    }

    static String ok(String data) {
        return "{\"success\":true,\"data\":" + data + "}";
    }

    static String refused(Runnable call) {
        return assertThrows(ConfigurationException.class, call::run).getMessage();
    }

    static IdentityAgentMandateRequest mandate() {
        return IdentityAgentMandateRequest.create("customer-test-42", "agent.example")
                .limits("50000", "200000", "TRY")
                .validUntil(Instant.parse("2027-01-08T00:00:00Z"));
    }

    @Test
    void theControlRoutesAndValuesAreOnTheTable() {
        Map<String, String[]> expected = Map.ofEntries(
                Map.entry("revokeAllAgentMandates", new String[] {"POST", "/api/v1/identity/agent-mandates/revoke-all"}),
                Map.entry("searchAgentMandates", new String[] {"POST", "/api/v1/identity/agent-mandates/search"}),
                Map.entry("createAgentMandateDelegation",
                        new String[] {"POST", "/api/v1/identity/agent-mandates/:mandateId/delegations"}),
                Map.entry("getAgentMandateChain", new String[] {"GET", "/api/v1/identity/agent-mandates/:mandateId/chain"}),
                Map.entry("getAgentEmergencyStop", new String[] {"GET", "/api/v1/identity/agents/policy/emergency-stop"}),
                Map.entry("setAgentEmergencyStop", new String[] {"PUT", "/api/v1/identity/agents/policy/emergency-stop"}),
                Map.entry("getAgentIssuerHistory",
                        new String[] {"GET", "/api/v1/identity/agents/issuers/:issuerId/history"}),
                Map.entry("listAgentEndpointDomains", new String[] {"GET", "/api/v1/identity/agents/endpoint-domains"}),
                Map.entry("addAgentEndpointDomain", new String[] {"POST", "/api/v1/identity/agents/endpoint-domains"}),
                Map.entry("removeAgentEndpointDomain",
                        new String[] {"DELETE", "/api/v1/identity/agents/endpoint-domains/:domainId"}),
                Map.entry("listAgentPublisherDirectory",
                        new String[] {"GET", "/api/v1/identity/agents/publisher-directory"}),
                Map.entry("enableAgentPublisherDirectoryEntry",
                        new String[] {"POST", "/api/v1/identity/agents/publisher-directory/:directoryId/enable"}),
                Map.entry("disableAgentPublisherDirectoryEntry",
                        new String[] {"DELETE", "/api/v1/identity/agents/publisher-directory/:directoryId"}));
        expected.forEach((name, row) -> {
            assertEquals(row[0], IdentityRoutes.route(name).method(), name);
            assertEquals(row[1], IdentityRoutes.route(name).path(), name);
            assertFalse(IdentityRoutes.route(name).idempotencyKey(), name);
        });
        assertFalse(IdentityRoutes.route("createAgentMandate").required().contains("limits"));
        assertTrue(IdentityRoutes.route("createAgentMandate").optional().contains("delegation"));
        assertTrue(IdentityRoutes.route("listAgentMandates").query().contains("parentMandateId"));
        assertEquals("include", IdentityRoutes.AGENT_VERIFY_FIELDS.get(14));
        assertEquals(List.of("integrity", "delegation", "confirmation"),
                IdentityRoutes.AGENT_MANDATE_CREATE_FIELDS.subList(11, 14));
        assertFalse(IdentityRoutes.AGENT_DELEGATION_CREATE_FIELDS.contains("confirmation"));
        assertEquals(List.of("subjectRef", "issuerId", "reason"), IdentityRoutes.AGENT_REVOKE_ALL_FIELDS);
        assertEquals(List.of("subjectRef", "status", "issuerId", "limit", "cursor"),
                IdentityRoutes.AGENT_MANDATE_SEARCH_FIELDS);
        assertEquals(List.of("suspended", "reason"), IdentityRoutes.AGENT_EMERGENCY_STOP_FIELDS);
        assertEquals(List.of("allowed", "maxDepth"), IdentityRoutes.AGENT_MANDATE_DELEGATION_FIELDS);
        assertEquals(List.of("agent_operations_suspended", "issuer_inactive", "parent_not_active",
                "amount_not_allowed"), IdentityAgentValues.MANDATE_REASON_CODES.subList(27, 31));
        assertEquals(List.of("agent_operations_suspended", "issuer_inactive", "parent_not_active"),
                IdentityAgentValues.RESERVATION_OUTCOMES.subList(14, 17));
        assertEquals("agent_operations_suspended", IdentityAgentValues.CONSUMPTION_SKIP_REASONS.get(9));
        assertEquals("agent_operations_suspended", IdentityAgentValues.RECOMMENDATION_REASON_CODES.get(8));
        assertEquals("mandate_revoked", IdentityAgentValues.RESERVATION_RELEASE_REASONS.get(3));
        assertEquals(List.of("trust", "agentHistory"), IdentityAgentValues.VERIFY_INCLUDE_VALUES);
        assertEquals(List.of("verified", "unverified", "failed"), IdentityAgentValues.TRUST_PUBLISHER_STATES);
        assertEquals(10, IdentityAgentValues.ENDPOINT_DOMAIN_REJECTIONS.size());
        assertEquals(List.of("identity.agent_mandate.delegation_refused", "identity.agent_policy.invalid_input",
                "identity.agent_history.invalid_input", "identity.agent_history.issuer_not_found",
                "identity.agent_registry.invalid_input", "identity.agent_endpoint_domain.invalid_input", "identity.agent_endpoint_domain.limit_reached",
                "identity.agent_endpoint_domain.not_found", "identity.agent_publisher_directory.invalid_input",
                "identity.agent_publisher_directory.not_found", "identity.agent_publisher_directory.not_enabled",
                "identity.agent_publisher_directory.entry_suspended",
                "identity.agent_publisher_directory.issuer_conflict"),
                IdentityAgentValues.ErrorCode.ALL.subList(36, 49));
    }

    @Test
    @SuppressWarnings("unchecked")
    void revokeAllRepeatsWhileHasMore() {
        transport.enqueue(200, ok("{\"selector\":\"subject\",\"mandatesRevoked\":500,\"alreadyRevoked\":0,"
                + "\"reservationsReleased\":3,\"sessionsEnded\":2,\"processed\":500,\"hasMore\":true,\"batchLimit\":500}"));
        transport.enqueue(200, ok("{\"selector\":\"subject\",\"mandatesRevoked\":4,\"alreadyRevoked\":1,"
                + "\"reservationsReleased\":0,\"sessionsEnded\":0,\"processed\":5,\"hasMore\":false,\"batchLimit\":500}"));
        IdentityAgentMandateRevokeAllRequest request = IdentityAgentMandateRevokeAllRequest.create()
                .subjectRef("customer-test-42").reason("customer_request");
        int revoked = 0;
        Map<String, Object> result;
        do {
            result = identity.agentMandates().revokeAll(request);
            revoked += ((Number) result.get("mandatesRevoked")).intValue();
        } while (Boolean.TRUE.equals(result.get("hasMore")));
        assertEquals(504, revoked);
        RecordingTransport.Call call = transport.apiCalls().get(0);
        assertEquals("POST", call.method);
        assertEquals(MANDATES + "/revoke-all", call.url);
        assertEquals(Map.of("subjectRef", "customer-test-42", "reason", "customer_request"),
                Json.parseObject(call.body));
        assertEquals(call.body, transport.apiCalls().get(1).body);

        assertTrue(refused(() -> identity.agentMandates().revokeAll(IdentityAgentMandateRevokeAllRequest.create()))
                .contains("Exactly one of subjectRef and issuerId"));
        assertTrue(refused(() -> identity.agentMandates().revokeAll(IdentityAgentMandateRevokeAllRequest.create()
                .subjectRef("customer-test-42").issuerId("agent.example"))).contains("Exactly one"));
        String message = refused(() -> identity.agentMandates().revokeAll(IdentityAgentMandateRevokeAllRequest.create()
                .subjectRef(" customer-test-42")));
        assertTrue(message.contains("subjectRef has an invalid format"));
        assertFalse(message.contains("customer-test-42"));
        refused(() -> identity.agentMandates().revokeAll(IdentityAgentMandateRevokeAllRequest.create()
                .issuerId("bad issuer")));
        assertEquals(2, transport.apiCalls().size());
    }

    @Test
    void searchPostsTheCustomerIdInTheBodyAndReturnsAPage() {
        transport.enqueue(200, "{\"success\":true,\"data\":[{\"id\":\"" + MANDATE_ID + "\",\"status\":\"active\"}],"
                + "\"pageInfo\":{\"hasMore\":true,\"nextCursor\":\"cur_test_2\"}}");
        transport.enqueue(200, "{\"success\":true,\"data\":[],\"pageInfo\":{\"hasMore\":false}}");
        RoutePage page = identity.agentMandates().search(IdentityAgentMandateSearchRequest.create("customer-test-42")
                .status("active").issuerId("agent.example").limit(20).cursor("cur_test_1"));
        RecordingTransport.Call call = transport.apiCalls().get(0);
        assertEquals("POST", call.method);
        assertEquals(MANDATES + "/search", call.url);
        assertFalse(call.url.contains("customer-test-42"));
        Map<String, Object> sent = Json.parseObject(call.body);
        assertEquals(20, ((Number) sent.remove("limit")).intValue());
        assertEquals(Map.of("subjectRef", "customer-test-42", "status", "active", "issuerId", "agent.example",
                "cursor", "cur_test_1"), sent);
        assertEquals(MANDATE_ID, page.items().get(0).get("id"));
        assertTrue(page.hasMore());
        assertEquals("cur_test_2", page.nextCursor().orElse(null));
        identity.agentMandates().search(IdentityAgentMandateSearchRequest.create("customer-test-42"));
        assertEquals(Map.of("subjectRef", "customer-test-42"), Json.parseObject(transport.apiCalls().get(1).body));

        assertTrue(refused(() -> identity.agentMandates().search(IdentityAgentMandateSearchRequest.create(null)))
                .contains("subjectRef is required"));
        String message = refused(() -> identity.agentMandates().search(
                IdentityAgentMandateSearchRequest.create(" customer-test-42")));
        assertTrue(message.contains("subjectRef has an invalid format"));
        assertFalse(message.contains("customer-test-42"));
        assertTrue(refused(() -> identity.agentMandates().search(IdentityAgentMandateSearchRequest.create("customer-test-42")
                .status("paused"))).contains("status must be one of"));
        assertTrue(refused(() -> identity.agentMandates().search(IdentityAgentMandateSearchRequest.create("customer-test-42")
                .issuerId("bad issuer"))).contains("issuerId has an invalid format"));
        assertTrue(refused(() -> identity.agentMandates().search(IdentityAgentMandateSearchRequest.create("customer-test-42")
                .limit(101))).contains("limit must be an integer from 1 to 100"));
        assertEquals(2, transport.apiCalls().size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void emergencyStopNeedsAReasonToTurnOn() {
        transport.enqueue(200, ok("{\"changed\":true,\"suspended\":true,\"version\":4,\"changedBy\":\"api_key:mk_test\","
                + "\"changedAt\":\"2026-12-08T10:00:00.000Z\",\"reason\":\"suspected agent abuse\",\"history\":[]}"));
        transport.enqueue(200, ok("{\"suspended\":false,\"version\":null,\"changedBy\":null,\"changedAt\":null,"
                + "\"reason\":null,\"history\":[]}"));
        transport.enqueue(200, ok("{\"changed\":true,\"suspended\":false,\"version\":5,\"history\":[]}"));
        assertEquals(Boolean.TRUE, identity.agents().setEmergencyStop(true, "suspected agent abuse").get("changed"));
        assertNull(identity.agents().getEmergencyStop().get("version"));
        identity.agents().setEmergencyStop(false, "   ");   // a blank reason is dropped when turning it off
        List<RecordingTransport.Call> calls = transport.apiCalls();
        assertEquals("PUT", calls.get(0).method);
        assertEquals(AGENTS + "/policy/emergency-stop", calls.get(0).url);
        assertEquals(Map.of("suspended", true, "reason", "suspected agent abuse"), Json.parseObject(calls.get(0).body));
        assertEquals("GET", calls.get(1).method);
        assertEquals(Map.of("suspended", false), Json.parseObject(calls.get(2).body));

        assertTrue(refused(() -> identity.agents().setEmergencyStop(true, null)).contains("reason is required"));
        refused(() -> identity.agents().setEmergencyStop(true, "   "));
        refused(() -> identity.agents().setEmergencyStop(true, "r".repeat(257)));
        assertEquals(3, transport.apiCalls().size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void delegationChainAndParentFilter() {
        transport.enqueue(200, ok("{\"id\":\"" + MANDATE_ID + "\",\"status\":\"active\","
                + "\"delegation\":{\"allowed\":true,\"maxDepth\":2}}"));
        transport.enqueue(200, ok("{\"id\":\"" + CHILD_ID + "\",\"parentMandateId\":\"" + MANDATE_ID
                + "\",\"rootMandateId\":\"" + MANDATE_ID + "\",\"depth\":1,\"delegatedByIssuerId\":\"agent.example\","
                + "\"replayed\":false}"));
        transport.enqueue(200, ok("{\"mandateId\":\"" + CHILD_ID + "\",\"depth\":1,\"ancestors\":[{\"id\":\""
                + MANDATE_ID + "\",\"depth\":0,\"status\":\"active\",\"agentIssuerId\":\"agent.example\","
                + "\"delegatedByIssuerId\":null,\"validUntil\":\"2027-01-08T00:00:00.000Z\"}],\"children\":[],"
                + "\"childrenHasMore\":false}"));
        transport.enqueue(200, "{\"success\":true,\"data\":[],\"pageInfo\":{\"hasMore\":false,\"nextCursor\":null}}");
        transport.enqueue(200, ok("{\"id\":\"" + CHILD_ID + "\",\"replayed\":true}"));
        identity.agentMandates().create(mandate().delegation(2));
        IdentityAgentMandateDelegationRequest child = IdentityAgentMandateDelegationRequest.create(
                IdentityAgentMandateRequest.create("customer-test-42", "partner-agent.example")
                        .limits("10000", "50000", "TRY")
                        .validUntil(Instant.parse("2027-01-01T00:00:00Z")),
                "delegation-test-0001").httpSignature(IdentityAgentSessionTest.signature());
        assertEquals(1, ((Number) identity.agentMandates().createDelegation(MANDATE_ID, child).get("depth")).intValue());
        assertEquals(1, ((List<?>) identity.agentMandates().getChain(CHILD_ID).get("ancestors")).size());
        identity.agentMandates().list(IdentityAgentMandateFilter.create().parentMandateId(MANDATE_ID));
        identity.agentMandates().createDelegation(MANDATE_ID, IdentityAgentMandateDelegationRequest.create(
                IdentityAgentMandateRequest.create("customer-test-42", "partner-agent.example")
                        .actions(List.of(IdentityAgentMandateAction.create("account.balance_read")))
                        .validUntil(Instant.parse("2027-01-01T00:00:00Z")),
                "delegation-test-0002").httpSignature(IdentityAgentSessionTest.signature()));
        // The no-money rule applies to a delegation as to a create.
        assertTrue(refused(() -> identity.agentMandates().createDelegation(MANDATE_ID,
                IdentityAgentMandateDelegationRequest.create(IdentityAgentMandateRequest.create("customer-test-42",
                        "partner-agent.example").validUntil(Instant.parse("2027-01-01T00:00:00Z")),
                        "delegation-test-0004").httpSignature(IdentityAgentSessionTest.signature())))
                .contains("a no-money mandate"));

        List<RecordingTransport.Call> calls = transport.apiCalls();
        Map<String, Object> delegation = (Map<String, Object>) Json.parseObject(calls.get(0).body).get("delegation");
        assertEquals(Boolean.TRUE, delegation.get("allowed"));
        assertEquals(2, ((Number) delegation.get("maxDepth")).intValue());
        assertEquals(MANDATES + "/" + MANDATE_ID + "/delegations", calls.get(1).url);
        Map<String, Object> childBody = Json.parseObject(calls.get(1).body);
        assertEquals("delegation-test-0001", childBody.get("idempotencyKey"));
        assertTrue(childBody.containsKey("agentProof"));
        assertFalse(childBody.containsKey("confirmation"));
        assertEquals(MANDATES + "/" + CHILD_ID + "/chain", calls.get(2).url);
        assertEquals(MANDATES + "?parentMandateId=" + MANDATE_ID, calls.get(3).url);
        assertFalse(Json.parseObject(calls.get(4).body).containsKey("limits"));

        assertTrue(refused(() -> identity.agentMandates().createDelegation(MANDATE_ID,
                IdentityAgentMandateDelegationRequest.create(mandate(), "delegation-test-0003")))
                .contains("agentProof.httpSignature is required"));
        assertTrue(refused(() -> identity.agentMandates().createDelegation(MANDATE_ID,
                IdentityAgentMandateDelegationRequest.create(mandate().confirmation(
                        IdentityAgentConfirmation.webauthn("8d7e6f5a-4b3c-4d2e-9f1a-0b1c2d3e4f5a", "Y3JlZA",
                                "Y2xpZW50", "YXV0aA", "c2ln")), "delegation-test-0003")
                        .httpSignature(IdentityAgentSessionTest.signature())))
                .contains("confirmation is not accepted"));
        assertTrue(refused(() -> identity.agentMandates().create(mandate().delegation(4)))
                .contains("delegation.maxDepth must be an integer from 1 to 3"));
        assertEquals(5, transport.apiCalls().size());
    }

    @Test
    void aMandateWithoutMoneyNeedsActions() {
        transport.enqueue(200, ok("{\"id\":\"" + MANDATE_ID + "\",\"limits\":{\"perTransactionMax\":null,"
                + "\"totalMax\":null,\"currency\":null,\"maxCount\":null}}"));
        IdentityAgentMandateRequest reads = IdentityAgentMandateRequest.create("customer-test-42", "agent.example")
                .actions(List.of(IdentityAgentMandateAction.create("account.balance_read")))
                .validUntil(Instant.parse("2027-01-08T00:00:00Z"));
        identity.agentMandates().create(reads);
        assertFalse(Json.parseObject(transport.onlyApiCall().body).containsKey("limits"));
        assertTrue(refused(() -> identity.agentMandates().create(IdentityAgentMandateRequest
                .create("customer-test-42", "agent.example").validUntil(Instant.parse("2027-01-08T00:00:00Z"))))
                .contains("a no-money mandate"));
        refused(() -> identity.agentMandates().create(IdentityAgentMandateRequest.create("customer-test-42",
                "agent.example").actions(List.of(IdentityAgentMandateAction.create("custom:read_points")))
                .validUntil(Instant.parse("2027-01-08T00:00:00Z"))));
        refused(() -> identity.agentMandates().create(IdentityAgentMandateRequest.create("customer-test-42",
                "agent.example").actions(List.of(IdentityAgentMandateAction.create("account.unknown_read")))
                .validUntil(Instant.parse("2027-01-08T00:00:00Z"))));
        assertTrue(refused(() -> identity.agentMandates().create(IdentityAgentMandateRequest.create("customer-test-42",
                "agent.example").actions(List.of(IdentityAgentMandateAction.create("account.balance_read")))
                .confirmationAbove("0").validUntil(Instant.parse("2027-01-08T00:00:00Z"))))
                .contains("confirmationAbove needs the money limits"));
        assertTrue(refused(() -> identity.agentMandates().create(IdentityAgentMandateRequest.create("customer-test-42",
                "agent.example").actions(List.of(IdentityAgentMandateAction.create("account.balance_read")))
                .velocity(List.of(IdentityAgentMandateVelocity.create(3600).maxAmount("1000")))
                .validUntil(Instant.parse("2027-01-08T00:00:00Z"))))
                .contains("velocity[0].maxAmount needs the money limits"));
        assertEquals(1, transport.apiCalls().size());
    }

    @Test
    void verifyIncludeAndIssuerHistory() {
        transport.enqueue(200, ok("{\"verificationId\":\"agv_0123456789abcdef0123456789abcdef\","
                + "\"trust\":{\"publisher\":\"verified\",\"session\":{\"status\":\"not_presented\"},\"bodyBound\":false,"
                + "\"userConfirmed\":false,\"history\":null},\"agentHistory\":null}"));
        transport.enqueue(200, ok("{\"issuerId\":\"agent.example/v1:bot@x\",\"keyId\":null}"));
        transport.enqueue(404, "{\"success\":false,\"code\":\"identity.agent_history.issuer_not_found\","
                + "\"message\":\"Agent issuer not found.\"}");
        Map<String, Object> answer = identity.agents().verify(IdentityAgentVerifyRequest.create("mcp", "verify-test-01")
                .httpSignature(IdentityAgentSessionTest.signature()).include(List.of("trust", "agentHistory")));
        assertTrue(answer.containsKey("trust"));
        assertEquals(List.of("trust", "agentHistory"), Json.parseObject(transport.apiCalls().get(0).body).get("include"));
        identity.agents().getIssuerHistory("agent.example/v1:bot@x", "kid-test");
        // The same bytes as Node's encodeURIComponent("agent.example/v1:bot@x").
        assertEquals(AGENTS + "/issuers/agent.example%2Fv1%3Abot%40x/history?keyId=kid-test",
                transport.apiCalls().get(1).url);
        LunixiApiException missing = assertThrows(LunixiApiException.class,
                () -> identity.agents().getIssuerHistory("unknown.example"));
        assertEquals(404, missing.statusCode());
        assertEquals(IdentityAgentValues.ErrorCode.HISTORY_ISSUER_NOT_FOUND, missing.code().orElse(null));

        refused(() -> identity.agents().verify(IdentityAgentVerifyRequest.create("mcp", "verify-test-01")
                .include(List.of("score"))));
        refused(() -> identity.agents().verify(IdentityAgentVerifyRequest.create("mcp", "verify-test-01")
                .include(List.of("trust", "agentHistory", "trust"))));
        assertTrue(refused(() -> identity.agents().verify(IdentityAgentVerifyRequest.create("mcp", "verify-test-01")
                .include(List.of("trust", "trust")))).contains("include[1] is listed twice"));
        refused(() -> identity.agents().getIssuerHistory("bad issuer"));
        refused(() -> identity.agents().getIssuerHistory("agent.example", "bad key"));
        assertEquals(3, transport.apiCalls().size());
    }

    @Test
    void endpointDomainsFollowTheServerRules() {
        String domain = "{\"id\":\"" + DOMAIN_ID + "\",\"domain\":\"mcp.shop.example\",\"createdBy\":\"api_key:mk_test\","
                + "\"createdAt\":\"2026-12-08T10:00:00.000Z\"}";
        transport.enqueue(200, ok("{\"items\":[" + domain + "],\"maxItems\":50}"));
        transport.enqueue(200, ok("{\"added\":true,\"domain\":" + domain + "}"));
        transport.enqueue(200, ok("{\"removed\":true,\"domain\":" + domain + "}"));
        assertEquals(50, ((Number) identity.agents().listEndpointDomains().get("maxItems")).intValue());
        assertEquals(Boolean.TRUE, identity.agents().addEndpointDomain("MCP.Shop.Example").get("added"));
        assertEquals(Boolean.TRUE, identity.agents().removeEndpointDomain(DOMAIN_ID).get("removed"));
        List<RecordingTransport.Call> calls = transport.apiCalls();
        assertEquals(Map.of("domain", "MCP.Shop.Example"), Json.parseObject(calls.get(1).body));
        assertEquals("DELETE", calls.get(2).method);
        assertEquals(AGENTS + "/endpoint-domains/" + DOMAIN_ID, calls.get(2).url);

        for (String valid : List.of("mcp.shop.example", "api.shop.example:8443", "shop.example.", " a-b.example:443 ")) {
            assertNull(AgentRequest.endpointDomainRejection(valid), valid);
        }
        Map<String, String> invalid = Map.ofEntries(
                Map.entry("", "required"), Map.entry("a".repeat(261), "too_long"),
                Map.entry("https://mcp.shop.example", "scheme_not_allowed"),
                Map.entry("mcp.shop .example", "whitespace_not_allowed"),
                Map.entry("*.shop.example", "wildcard_not_allowed"), Map.entry("user@shop.example", "userinfo_not_allowed"),
                Map.entry("shop.example/mcp", "path_not_allowed"), Map.entry("[::1]", "ip_literal_not_allowed"),
                Map.entry("shop.example:0", "invalid_port"), Map.entry("shop.example:65536", "invalid_port"),
                Map.entry("10.0.0.1", "ip_literal_not_allowed"), Map.entry("::1", "ip_literal_not_allowed"),
                Map.entry("localhost", "invalid_hostname"), Map.entry("-shop.example", "invalid_hostname"),
                Map.entry("shop.123", "invalid_hostname"), Map.entry("sh_op.example", "invalid_hostname"));
        invalid.forEach((raw, reason) -> assertEquals(reason, AgentRequest.endpointDomainRejection(raw), raw));
        refused(() -> identity.agents().addEndpointDomain("*.shop.example"));
        refused(() -> identity.agents().removeEndpointDomain("domain-1"));
        assertEquals(3, transport.apiCalls().size());
    }

    @Test
    void publisherDirectory() {
        String entry = "{\"directoryId\":\"example-agent\",\"displayName\":\"Example Agent\",\"issuerId\":\"agent.example\","
                + "\"signatureAgent\":\"https://agent.example\",\"keyDirectoryUrl\":\"https://agent.example/keys\","
                + "\"status\":\"listed\",\"enabled\":true,\"issuerStatus\":\"active\","
                + "\"updatedAt\":\"2026-12-08T10:00:00.000Z\"}";
        transport.enqueue(200, ok("{\"items\":[" + entry + "]}"));
        transport.enqueue(200, ok("{\"changed\":true,\"entry\":" + entry + "}"));
        transport.enqueue(200, ok("{\"changed\":false,\"directoryId\":\"example-agent\"}"));
        transport.enqueue(409, "{\"success\":false,\"code\":\"identity.agent_publisher_directory.entry_suspended\","
                + "\"message\":\"Suspended.\"}");
        assertEquals(1, ((List<?>) identity.agents().listPublisherDirectory().get("items")).size());
        assertEquals(Boolean.TRUE, identity.agents().enablePublisherDirectoryEntry("example-agent").get("changed"));
        assertEquals(Boolean.FALSE, identity.agents().disablePublisherDirectoryEntry("example-agent").get("changed"));
        LunixiApiException suspended = assertThrows(LunixiApiException.class,
                () -> identity.agents().enablePublisherDirectoryEntry("example-agent"));
        assertEquals(409, suspended.statusCode());
        List<RecordingTransport.Call> calls = transport.apiCalls();
        assertEquals("POST", calls.get(1).method);
        assertEquals(AGENTS + "/publisher-directory/example-agent/enable", calls.get(1).url);
        assertEquals("DELETE", calls.get(2).method);
        assertEquals(AGENTS + "/publisher-directory/example-agent", calls.get(2).url);
        for (String id : List.of("Example", "-agent", "a".repeat(65), "agent/x")) {
            refused(() -> identity.agents().enablePublisherDirectoryEntry(id));
        }
        assertEquals(4, transport.apiCalls().size());
    }
}
