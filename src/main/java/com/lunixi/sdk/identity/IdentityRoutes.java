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
            "mandateId", "amount", "currency", "subjectRef", "context", "consume");

    /** Body of {@code agentMandates.create}. */
    public static final List<String> AGENT_MANDATE_CREATE_FIELDS = List.of("subject", "agent", "limits", "scope",
            "validFrom", "validUntil");

    /** The routes by operation name, in catalog order. */
    public static final Map<String, Route> ROUTES;

    private static final String LIVE = "/api/v1/identity/live-sessions";
    private static final String AGENTS = "/api/v1/identity/agents";
    private static final String MANDATES = "/api/v1/identity/agent-mandates";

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
                .withOptional("mandateId", "amount", "currency", "subjectRef", "context", "consume"));
        routes.put("createAgentMandate", Route.of("POST", MANDATES)
                .withRequired("subject", "agent", "limits", "validUntil")
                .withOptional("scope", "validFrom"));
        routes.put("getAgentMandate", Route.of("GET", MANDATES + "/:mandateId"));
        routes.put("listAgentMandates", Route.of("GET", MANDATES).withQuery("limit", "cursor", "status"));
        routes.put("revokeAgentMandate", Route.of("POST", MANDATES + "/:mandateId/revoke").withOptional("reason"));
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
