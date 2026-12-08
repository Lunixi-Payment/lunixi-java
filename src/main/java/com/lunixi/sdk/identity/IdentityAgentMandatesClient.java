package com.lunixi.sdk.identity;

import java.util.Map;

import com.lunixi.sdk.http.RoutePage;
import com.lunixi.sdk.internal.CursorPages;
import com.lunixi.sdk.internal.RouteRequest;

/**
 * Agent mandates — {@code /api/v1/identity/agent-mandates}, {@code client.identity().agentMandates()}.
 *
 * <p>A mandate records what a user allowed an agent to do: for which customer ({@code subject.id}, stored only as a
 * keyed hash), which agent, the amount limits (minor-unit strings) and the validity window. It is evidence; it does
 * not start or stop a payment. Debiting happens through {@link IdentityAgentsClient#verify} with {@code consume}. A
 * mandate that does not exist or belongs to another merchant throws
 * {@link com.lunixi.sdk.exception.LunixiApiException} with status 404 and code
 * {@link IdentityAgentValues.ErrorCode#MANDATE_NOT_FOUND}. The signed document ({@code documentJws},
 * {@code signingKid}) is returned only for an asymmetric signature ({@code documentVerifiable} true).
 */
public final class IdentityAgentMandatesClient {

    private final RouteRequest routes;

    IdentityAgentMandatesClient(RouteRequest routes) {
        this.routes = routes;
    }

    /**
     * @param request the mandate
     * @return the created mandate ({@code id}, {@code status}, {@code limits}, {@code usage}, {@code validUntil}, …)
     */
    public Map<String, Object> create(IdentityAgentMandateRequest request) {
        Map<String, Object> body = AgentRequest.mandateBody(request);
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("createAgentMandate", Map.of(), null, body,
                null)));
    }

    /**
     * @param mandateId the mandate UUID
     * @return the mandate ({@code data})
     */
    public Map<String, Object> get(String mandateId) {
        Map<String, String> params = RouteRequest.params("mandateId", AgentRequest.mandateId(mandateId));
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("getAgentMandate", params, null, null, null)));
    }

    /** @return the first page of mandates, newest first */
    public RoutePage list() {
        return list(null);
    }

    /**
     * One page, newest first (keyset). Send {@link RoutePage#nextCursor()} back unchanged as the cursor.
     *
     * @param filter {@code limit} (1-100), {@code cursor}, {@code status}, or {@code null}
     * @return one page of mandates
     */
    public RoutePage list(IdentityAgentMandateFilter filter) {
        Map<String, Object> query = AgentRequest.listQuery(filter);
        return new RoutePage(AgentRequest.rejectFailure(routes.send("listAgentMandates", Map.of(), query, null,
                null)));
    }

    /**
     * Every mandate matching the filter, page by page (pages are fetched lazily, as the rows are consumed).
     *
     * @param filter the filter of the first page, or {@code null}; its cursor, when given, is where the walk starts
     * @return an iterable over every mandate
     */
    public Iterable<Map<String, Object>> iterate(IdentityAgentMandateFilter filter) {
        IdentityAgentMandateFilter seed = filter == null ? IdentityAgentMandateFilter.create() : filter.copy();
        Map<String, Object> first = AgentRequest.listQuery(seed);
        return CursorPages.iterate(first, pageFilters -> {
            IdentityAgentMandateFilter page = seed.copy();
            page.cursor = pageFilters.get("cursor") instanceof String cursor ? cursor : null;
            return list(page);
        }, RoutePage::items, page -> page.hasMore() ? page.nextCursor().orElse(null) : null);
    }

    /**
     * Revokes a mandate; revoking a revoked mandate returns it unchanged.
     *
     * @param mandateId the mandate UUID
     * @return the mandate ({@code data})
     */
    public Map<String, Object> revoke(String mandateId) {
        return revoke(mandateId, null);
    }

    /**
     * Revokes a mandate; revoking a revoked mandate returns it unchanged.
     *
     * @param mandateId the mandate UUID
     * @param reason    the reason (at most 256 characters), or {@code null}
     * @return the mandate ({@code data})
     */
    public Map<String, Object> revoke(String mandateId, String reason) {
        Map<String, String> params = RouteRequest.params("mandateId", AgentRequest.mandateId(mandateId));
        Map<String, Object> body = AgentRequest.revokeBody(reason);
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("revokeAgentMandate", params, null, body,
                null)));
    }
}
