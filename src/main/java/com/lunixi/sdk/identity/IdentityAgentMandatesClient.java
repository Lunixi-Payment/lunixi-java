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
 *
 * <p>A mandate created with {@code actions}, {@code tools}, {@code audience}, {@code velocity} or
 * {@code confirmationAbove} returns them, with references as keyed hashes ({@code limits.dataScope.accountHashes},
 * {@code limits.allowList.recipientHashes}, {@code instrumentHashes}, {@code institutionHashes}), the
 * {@code actionCatalogVersion} it was created with and, once used, {@code actionUsage} per action code
 * ({@code consumedTotal}, {@code consumedCount}). A mandate without them is returned as before.
 *
 * <p>Every mandate carries {@code userConfirmation} ({@code method} {@code none} or {@code passkey},
 * {@code confirmed}, and when confirmed {@code confirmedAt} and {@code credentialIdHash}). After the customer's data
 * is erased, {@code subject.hash} is {@code null}, {@code subjectErasedAt} is set and the mandate is revoked. A
 * mandate limited to one agent actor ({@code agent.actorId}) refuses a call that does not present that actor
 * ({@code agent_mismatch}).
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
     * A single-use challenge (5 minutes) for the user's confirmation of the mandate you are about to create
     * ({@code POST /api/v1/identity/agent-mandates/confirmation-challenges}). Send the exact request you will create
     * the mandate with; the confirmation is bound to it ({@code confirmation} of the request is not sent here). Run
     * the passkey prompt on your page with {@code challenge} (base64url, used as is), then call {@link #create} with
     * the same request and {@link IdentityAgentMandateRequest#confirmation(IdentityAgentConfirmation)}. An assertion
     * that does not verify makes {@code create} fail with 400
     * {@link IdentityAgentValues.ErrorCode#MANDATE_CONFIRMATION_INVALID} ({@code details.reason} one of
     * {@link IdentityAgentValues#CONFIRMATION_REASON_CODES}).
     *
     * @param request the mandate request
     * @return the challenge: {@code challengeId}, {@code challenge}, {@code purpose} ({@code mandate_create}),
     *         {@code expiresAt}
     */
    public Map<String, Object> createConfirmationChallenge(IdentityAgentMandateRequest request) {
        Map<String, Object> body = AgentRequest.mandateChallengeBody(request);
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("createAgentMandateConfirmationChallenge",
                Map.of(), null, body, null)));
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
     * @param mandateId the mandate UUID
     * @return the first page of the mandate's holds, newest first
     */
    public RoutePage listReservations(String mandateId) {
        return listReservations(mandateId, null);
    }

    /**
     * The holds of a mandate, newest first (keyset): {@code id}, {@code status}
     * ({@link IdentityAgentValues#RESERVATION_STATUSES}; an open hold past its expiry reads {@code expired}),
     * {@code releaseReason}, {@code action}, {@code toolName}, {@code amount}, {@code currency},
     * {@code confirmationRequired}, {@code userConfirmed}, {@code createdAt}, {@code expiresAt}, {@code committedAt},
     * {@code releasedAt}. Send {@link RoutePage#nextCursor()} back unchanged as the cursor. A mandate that is not found
     * throws with status 404 and code {@link IdentityAgentValues.ErrorCode#MANDATE_NOT_FOUND}.
     *
     * @param mandateId the mandate UUID
     * @param filter    {@code limit} (1-100), {@code cursor}, {@code status}, or {@code null}
     * @return one page of holds
     */
    public RoutePage listReservations(String mandateId, IdentityAgentReservationFilter filter) {
        Map<String, String> params = RouteRequest.params("mandateId", AgentRequest.mandateId(mandateId));
        Map<String, Object> query = AgentRequest.reservationListQuery(filter);
        return new RoutePage(AgentRequest.rejectFailure(routes.send("listAgentMandateReservations", params, query,
                null, null)));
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
