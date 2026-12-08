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
            "integrationMode", "customer", "device", "session", "source", "account", "metadata", "paymentId");

    /**
     * Body of {@code agents.verify}. The idempotency key travels in the body ({@code idempotencyKey}), not as an
     * {@code Idempotency-Key} header.
     */
    public static final List<String> AGENT_VERIFY_FIELDS = List.of("agentProof", "surface", "idempotencyKey",
            "mandateId", "amount", "currency", "subjectRef", "context", "consume", "reserve", "reserveTtlSeconds",
            "action", "argumentsDigest");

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
            "validFrom", "validUntil", "actions", "tools", "audience", "velocity", "confirmationAbove", "confirmation");

    /** {@code context} of {@code agents.verify}. */
    public static final List<String> AGENT_VERIFY_CONTEXT_FIELDS = List.of("toolName", "productContext",
            "recipientRef", "accountRef", "lookbackDays", "instrumentRef", "institutionRef");

    /** Body of {@code agents.commitReservation} (the reservation id is in the path). */
    public static final List<String> AGENT_RESERVATION_COMMIT_FIELDS = List.of("amount", "argumentsDigest",
            "idempotencyKey", "confirmation");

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
                        "reserveTtlSeconds", "action", "argumentsDigest"));
        routes.put("commitAgentReservation", Route.of("POST", AGENTS + "/reservations/:reservationId/commit")
                .withRequired("idempotencyKey")
                .withOptional("amount", "argumentsDigest", "confirmation"));
        routes.put("confirmAgentReservation", Route.of("POST", AGENTS + "/reservations/:reservationId/confirm")
                .withRequired("confirmation", "idempotencyKey"));
        routes.put("releaseAgentReservation", Route.of("POST", AGENTS + "/reservations/:reservationId/release")
                .withRequired("idempotencyKey"));
        routes.put("createAgentReservationConfirmationChallenge",
                Route.of("POST", AGENTS + "/reservations/:reservationId/confirmation-challenge"));
        routes.put("listAgentVerifications", Route.of("GET", AGENTS + "/verifications")
                .withQuery("limit", "cursor", "classification", "mandateId", "action", "recommendation",
                        "createdFrom", "createdTo"));
        routes.put("getAgentVerification", Route.of("GET", AGENTS + "/verifications/:verificationId"));
        routes.put("getAgentPolicy", Route.of("GET", AGENTS + "/policy"));
        routes.put("createAgentMandate", Route.of("POST", MANDATES)
                .withRequired("subject", "agent", "limits", "validUntil")
                .withOptional("scope", "validFrom", "actions", "tools", "audience", "velocity", "confirmationAbove",
                        "confirmation"));
        routes.put("createAgentMandateConfirmationChallenge", Route.of("POST", MANDATES + "/confirmation-challenges")
                .withRequired("subject", "agent", "limits", "validUntil")
                .withOptional("scope", "validFrom", "actions", "tools", "audience", "velocity", "confirmationAbove"));
        routes.put("getAgentMandate", Route.of("GET", MANDATES + "/:mandateId"));
        routes.put("listAgentMandates", Route.of("GET", MANDATES).withQuery("limit", "cursor", "status"));
        routes.put("listAgentMandateReservations", Route.of("GET", MANDATES + "/:mandateId/reservations")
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
