package com.lunixi.sdk.identity;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.lunixi.sdk.http.Route;

/**
 * The identity route table ({@code IDENTITY_ROUTES} of the Node SDK and the shared catalog): every route of
 * {@code /api/v1/identity/*} the SDK calls. The surface is bearer-only; the browser fingerprint SDK uses the
 * publishable key ({@code /identity/sdk/init}), which is not here. The agent routes accept an API key only (a
 * dashboard session gets 403).
 */
public final class IdentityRoutes {

    /** Body of {@code analyze} / {@code analyzeSync}; the nested objects are forwarded as given. */
    public static final List<String> ANALYZE_FIELDS = List.of("subjectType", "subjectId", "productContext",
            "integrationMode", "customer", "device", "session", "source", "account", "metadata", "paymentId",
            "requestNonce", "telemetry");

    /** Longest {@code requestNonce} of the analysis the gateway accepts. */
    public static final int REQUEST_NONCE_MAX_LENGTH = 200;

    /**
     * Body of {@code agents.verify}. The idempotency key travels in the body ({@code idempotencyKey}), not as an
     * {@code Idempotency-Key} header.
     */
    public static final List<String> AGENT_VERIFY_FIELDS = List.of("agentProof", "surface", "idempotencyKey",
            "mandateId", "amount", "currency", "subjectRef", "context", "consume", "reserve", "reserveTtlSeconds",
            "action", "argumentsDigest", "sessionToken", "include");

    /** Body of {@code agents.openSession}. */
    public static final List<String> AGENT_SESSION_OPEN_FIELDS = List.of("agentProof", "surface", "mandateId",
            "subjectRef", "idempotencyKey", "ttlSeconds", "idleTimeoutSeconds", "context");

    /** {@code context} of {@code agents.openSession}. */
    public static final List<String> AGENT_SESSION_OPEN_CONTEXT_FIELDS = List.of("toolName");

    /** Body of {@code agents.introspectSession}: the token travels in the body, never in the URL. */
    public static final List<String> AGENT_SESSION_INTROSPECT_FIELDS = List.of("sessionToken", "agentProof");

    /** Body of {@code agents.refreshSession} (the session id is in the path). */
    public static final List<String> AGENT_SESSION_REFRESH_FIELDS = List.of("idempotencyKey", "ttlSeconds");

    /** Body of {@code agents.endSession} (the session id is in the path). */
    public static final List<String> AGENT_SESSION_END_FIELDS = List.of("endReason");

    /**
     * {@code agentProof.httpSignature} of {@code agents.verify}: the agent's signature headers and the request
     * components they cover, forwarded exactly as they reached your server; {@code contentDigest} is the request's
     * {@code Content-Digest} header and {@code bodyDigest} the digest you computed over the body you received.
     */
    public static final List<String> AGENT_HTTP_SIGNATURE_FIELDS = List.of("signature", "signatureInput",
            "signatureAgent", "method", "authority", "path", "query", "contentDigest", "bodyDigest");

    /**
     * Body of {@code agentMandates.create}; {@code agentMandates.createConfirmationChallenge} takes it without
     * {@code confirmation}.
     */
    public static final List<String> AGENT_MANDATE_CREATE_FIELDS = List.of("subject", "agent", "limits", "scope",
            "validFrom", "validUntil", "actions", "tools", "audience", "velocity", "confirmationAbove", "integrity",
            "delegation", "confirmation");

    /** {@code delegation} of {@code agentMandates.create}. */
    public static final List<String> AGENT_MANDATE_DELEGATION_FIELDS = List.of("allowed", "maxDepth");

    /**
     * Body of {@code agentMandates.createDelegation} (the parent mandate id is in the path): the create fields without
     * {@code confirmation}, plus the delegating agent's proof and the idempotency key.
     */
    public static final List<String> AGENT_DELEGATION_CREATE_FIELDS = List.of("subject", "agent", "limits",
            "scope", "validFrom", "validUntil", "actions", "tools", "audience", "velocity", "confirmationAbove",
            "integrity", "delegation", "agentProof", "idempotencyKey");

    /** Body of {@code agentMandates.revokeAll}: exactly one of {@code subjectRef} and {@code issuerId}. */
    public static final List<String> AGENT_REVOKE_ALL_FIELDS = List.of("subjectRef", "issuerId", "reason");

    /**
     * Body of {@code agentMandates.search}: {@code subjectRef} (required; your customer id, sent in the body and never
     * in a URL), {@code status}, {@code issuerId}, {@code limit}, {@code cursor}.
     */
    public static final List<String> AGENT_MANDATE_SEARCH_FIELDS = List.of("subjectRef", "status", "issuerId", "limit",
            "cursor");

    /** Body of {@code agents.setEmergencyStop}. */
    public static final List<String> AGENT_EMERGENCY_STOP_FIELDS = List.of("suspended", "reason");

    /** Body of {@code agents.addEndpointDomain}. */
    public static final List<String> AGENT_ENDPOINT_DOMAIN_FIELDS = List.of("domain");

    /** {@code limits} of {@code agentMandates.create}. */
    public static final List<String> AGENT_MANDATE_LIMITS_FIELDS = List.of("perTransactionMax", "totalMax", "currency",
            "maxCount");

    /** {@code trust} of a verify answer with {@code include} {@code trust}. */
    public static final List<String> AGENT_TRUST_FIELDS = List.of("publisher", "session", "bodyBound", "userConfirmed",
            "history");

    /** {@code agentHistory} of a verify answer with {@code include} {@code agentHistory}. */
    public static final List<String> AGENT_HISTORY_FIELDS = List.of("issuerId", "firstSeenAt", "lastSeenAt", "last24h",
            "last30d", "windowCapped");

    /** The answer of {@code agents.getIssuerHistory}. */
    public static final List<String> AGENT_ISSUER_HISTORY_FIELDS = List.of("issuerId", "firstSeenAt", "lastSeenAt",
            "last24h", "last30d", "windowCapped", "keyId", "mandateRefusals", "invalidConfirmations", "sessionsEnded",
            "computedAt");

    /** One link ({@code ancestors[]}, {@code children[]}) of {@code agentMandates.getChain}. */
    public static final List<String> AGENT_MANDATE_CHAIN_LINK_FIELDS = List.of("id", "depth", "status",
            "agentIssuerId", "delegatedByIssuerId", "validUntil");

    /** The answer of {@code agentMandates.revokeAll}. */
    public static final List<String> AGENT_REVOKE_ALL_RESULT_FIELDS = List.of("selector", "mandatesRevoked",
            "alreadyRevoked", "reservationsReleased", "sessionsEnded", "processed", "hasMore", "batchLimit");

    /** One entry ({@code items[]}) of {@code agents.listPublisherDirectory}. */
    public static final List<String> AGENT_PUBLISHER_DIRECTORY_ENTRY_FIELDS = List.of("directoryId", "displayName",
            "issuerId", "signatureAgent", "keyDirectoryUrl", "status", "enabled", "issuerStatus", "updatedAt");

    /** {@code integrity} of {@code agentMandates.create}. */
    public static final List<String> AGENT_MANDATE_INTEGRITY_FIELDS = List.of("requireBodyBound");

    /** One {@code actions[]} entry of {@code agentMandates.create}. */
    public static final List<String> AGENT_MANDATE_ACTION_FIELDS = List.of("code", "attributes", "limits",
            "requiresConfirmation", "requireBodyBound");

    /**
     * {@code context} of a reservation challenge answer ({@code recipientHash} only when the hold has a recipient).
     */
    public static final List<String> AGENT_CONFIRMATION_CONTEXT_FIELDS = List.of("typ", "v", "mandateId",
            "reservationId", "action", "amount", "currency", "recipientHash", "argumentsDigest", "agentIssuerId",
            "agentKeyId", "expiresAt");

    /** {@code statement} of a reservation challenge answer ({@code recipient} only when you sent one). */
    public static final List<String> AGENT_CONFIRMATION_STATEMENT_FIELDS = List.of("action", "amount", "currency",
            "recipient", "agentPublisher");

    /** {@code context} of {@code agents.verify}. */
    public static final List<String> AGENT_VERIFY_CONTEXT_FIELDS = List.of("toolName", "productContext",
            "recipientRef", "accountRef", "lookbackDays", "instrumentRef", "institutionRef");

    /** Body of {@code agents.commitReservation} (the reservation id is in the path). */
    public static final List<String> AGENT_RESERVATION_COMMIT_FIELDS = List.of("amount", "argumentsDigest",
            "idempotencyKey", "confirmation", "currency", "action", "recipientRef", "agentKeyId");

    /**
     * Body of {@code agents.createReservationConfirmationChallenge} (the reservation id is in the path; the body is
     * optional).
     */
    public static final List<String> AGENT_RESERVATION_CHALLENGE_FIELDS = List.of("recipientDisplay");

    /**
     * Body of {@code agents.confirmReservation} (the reservation id is in the path): the passkey assertion and the
     * idempotency key, both required.
     */
    public static final List<String> AGENT_RESERVATION_CONFIRM_FIELDS = List.of("confirmation", "idempotencyKey");

    /** Body of {@code agents.releaseReservation} (the reservation id is in the path). */
    public static final List<String> AGENT_RESERVATION_RELEASE_FIELDS = List.of("idempotencyKey");

    /**
     * {@code confirmation} of {@code agentMandates.create} and {@code agents.commitReservation}: the passkey assertion
     * ({@code type} is {@code webauthn}; the other values except {@code challengeId} are base64url).
     */
    public static final List<String> AGENT_CONFIRMATION_FIELDS = List.of("type", "challengeId", "credentialId",
            "clientDataJSON", "authenticatorData", "signature");

    /** Body of {@code agentConfirmationKeys.register}. */
    public static final List<String> AGENT_CONFIRMATION_KEY_REGISTER_FIELDS = List.of("subject", "credentialId",
            "publicKey", "algorithm", "rpId");

    /** {@code publicKey} (JWK) of {@code agentConfirmationKeys.register}: public members only. */
    public static final List<String> AGENT_CONFIRMATION_KEY_PUBLIC_KEY_FIELDS = List.of("kty", "crv", "x", "y", "n",
            "e", "alg", "use", "kid");

    /** The routes by operation name, in catalog order. */
    public static final Map<String, Route> ROUTES;

    private static final String LIVE = "/api/v1/identity/live-sessions";
    private static final String AGENTS = "/api/v1/identity/agents";
    private static final String MANDATES = "/api/v1/identity/agent-mandates";
    private static final String CONFIRMATION_KEYS = "/api/v1/identity/agent-confirmation-keys";

    static {
        Map<String, Route> routes = new LinkedHashMap<>();
        routes.put("analyzeSync", Route.of("POST", LIVE + "/analyze-sync").withOptional(ANALYZE_FIELDS));
        routes.put("analyze", Route.of("POST", LIVE + "/analyze").withOptional(ANALYZE_FIELDS));
        routes.put("accountLinks", Route.of("GET", LIVE + "/:traceId/account-links"));
        routes.put("getSession", Route.of("GET", LIVE + "/:traceId"));
        routes.put("relatedSessions", Route.of("GET", LIVE + "/:traceId/related-sessions").withQuery("limit"));
        routes.put("timeline", Route.of("GET", LIVE + "/:traceId/timeline"));
        routes.put("topSources", Route.of("GET", LIVE + "/top-sources").withQuery("days", "limit"));
        routes.put("listSessions", Route.of("GET", LIVE).withQuery("fingerprintId", "deviceId", "paymentId", "limit"));
        routes.put("verifyAgent", Route.of("POST", AGENTS + "/verify")
                .withRequired("agentProof", "surface", "idempotencyKey")
                .withOptional("mandateId", "amount", "currency", "subjectRef", "context", "consume", "reserve",
                        "reserveTtlSeconds", "action", "argumentsDigest", "sessionToken", "include"));
        routes.put("commitAgentReservation", Route.of("POST", AGENTS + "/reservations/:reservationId/commit")
                .withRequired("idempotencyKey")
                .withOptional("amount", "argumentsDigest", "confirmation", "currency", "action", "recipientRef",
                        "agentKeyId"));
        routes.put("confirmAgentReservation", Route.of("POST", AGENTS + "/reservations/:reservationId/confirm")
                .withRequired("confirmation", "idempotencyKey"));
        routes.put("releaseAgentReservation", Route.of("POST", AGENTS + "/reservations/:reservationId/release")
                .withRequired("idempotencyKey"));
        routes.put("createAgentReservationConfirmationChallenge",
                Route.of("POST", AGENTS + "/reservations/:reservationId/confirmation-challenge")
                        .withOptional(AGENT_RESERVATION_CHALLENGE_FIELDS).withOptionalBody());
        routes.put("getAgentReservationReceipt", Route.of("GET", AGENTS + "/reservations/:reservationId/receipt"));
        routes.put("listAgentVerifications", Route.of("GET", AGENTS + "/verifications")
                .withQuery("limit", "cursor", "classification", "mandateId", "action", "recommendation",
                        "sessionId", "createdFrom", "createdTo"));
        routes.put("getAgentVerification", Route.of("GET", AGENTS + "/verifications/:verificationId"));
        routes.put("getAgentPolicy", Route.of("GET", AGENTS + "/policy"));
        routes.put("getAgentEmergencyStop", Route.of("GET", AGENTS + "/policy/emergency-stop"));
        routes.put("setAgentEmergencyStop", Route.of("PUT", AGENTS + "/policy/emergency-stop")
                .withRequired("suspended")
                .withOptional("reason"));
        routes.put("getAgentIssuerHistory", Route.of("GET", AGENTS + "/issuers/:issuerId/history").withQuery("keyId"));
        routes.put("listAgentEndpointDomains", Route.of("GET", AGENTS + "/endpoint-domains"));
        routes.put("addAgentEndpointDomain", Route.of("POST", AGENTS + "/endpoint-domains").withRequired("domain"));
        routes.put("removeAgentEndpointDomain", Route.of("DELETE", AGENTS + "/endpoint-domains/:domainId"));
        routes.put("listAgentPublisherDirectory", Route.of("GET", AGENTS + "/publisher-directory"));
        routes.put("enableAgentPublisherDirectoryEntry",
                Route.of("POST", AGENTS + "/publisher-directory/:directoryId/enable"));
        routes.put("disableAgentPublisherDirectoryEntry",
                Route.of("DELETE", AGENTS + "/publisher-directory/:directoryId"));
        routes.put("openAgentSession", Route.of("POST", AGENTS + "/sessions")
                .withRequired("agentProof", "surface", "mandateId", "subjectRef", "idempotencyKey")
                .withOptional("ttlSeconds", "idleTimeoutSeconds", "context"));
        routes.put("introspectAgentSession", Route.of("POST", AGENTS + "/sessions/introspect")
                .withRequired("sessionToken")
                .withOptional("agentProof"));
        routes.put("refreshAgentSession", Route.of("POST", AGENTS + "/sessions/:sessionId/refresh")
                .withRequired("idempotencyKey")
                .withOptional("ttlSeconds"));
        routes.put("endAgentSession", Route.of("POST", AGENTS + "/sessions/:sessionId/end")
                .withOptional("endReason"));
        routes.put("createAgentMandate", Route.of("POST", MANDATES)
                .withRequired("subject", "agent", "validUntil")
                .withOptional("limits", "scope", "validFrom", "actions", "tools", "audience", "velocity",
                        "confirmationAbove", "integrity", "delegation", "confirmation"));
        routes.put("createAgentMandateConfirmationChallenge", Route.of("POST", MANDATES + "/confirmation-challenges")
                .withRequired("subject", "agent", "validUntil")
                .withOptional("limits", "scope", "validFrom", "actions", "tools", "audience", "velocity",
                        "confirmationAbove", "integrity", "delegation"));
        routes.put("revokeAllAgentMandates", Route.of("POST", MANDATES + "/revoke-all")
                .withOptional(AGENT_REVOKE_ALL_FIELDS));
        routes.put("searchAgentMandates", Route.of("POST", MANDATES + "/search")
                .withRequired("subjectRef")
                .withOptional("status", "issuerId", "limit", "cursor"));
        routes.put("createAgentMandateDelegation", Route.of("POST", MANDATES + "/:mandateId/delegations")
                .withRequired("subject", "agent", "validUntil", "agentProof", "idempotencyKey")
                .withOptional("limits", "scope", "validFrom", "actions", "tools", "audience", "velocity",
                        "confirmationAbove", "integrity", "delegation"));
        routes.put("getAgentMandateChain", Route.of("GET", MANDATES + "/:mandateId/chain"));
        routes.put("getAgentMandate", Route.of("GET", MANDATES + "/:mandateId"));
        routes.put("listAgentMandates", Route.of("GET", MANDATES)
                .withQuery("limit", "cursor", "status", "parentMandateId"));
        routes.put("listAgentMandateReservations", Route.of("GET", MANDATES + "/:mandateId/reservations")
                .withQuery("limit", "cursor", "status"));
        routes.put("listAgentMandateSessions", Route.of("GET", MANDATES + "/:mandateId/sessions")
                .withQuery("limit", "cursor", "status"));
        routes.put("revokeAgentMandate", Route.of("POST", MANDATES + "/:mandateId/revoke").withOptional("reason"));
        routes.put("registerAgentConfirmationKey", Route.of("POST", CONFIRMATION_KEYS)
                .withRequired("subject", "credentialId", "publicKey", "algorithm", "rpId"));
        routes.put("listAgentConfirmationKeys", Route.of("POST", CONFIRMATION_KEYS + "/query")
                .withRequired("subject")
                .withOptional("status", "limit", "cursor"));
        routes.put("revokeAgentConfirmationKey", Route.of("POST", CONFIRMATION_KEYS + "/:keyId/revoke"));
        ROUTES = Collections.unmodifiableMap(routes);
    }

    private IdentityRoutes() {
    }

    /**
     * @param name the operation name
     * @return its route
     * @throws IllegalArgumentException for an unknown name
     */
    public static Route route(String name) {
        Route route = ROUTES.get(name);
        if (route == null) {
            throw new IllegalArgumentException("Unknown identity route " + name + ".");
        }
        return route;
    }
}
