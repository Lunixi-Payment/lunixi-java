package com.lunixi.sdk.wallet;

import java.util.Map;

import com.lunixi.sdk.http.Envelope;

/**
 * Customer groups (segments): list groups and members, add or remove up to 1000 customers per request on a
 * manually managed group. Permissions {@code wallet:segment:read} / {@code wallet:segment:write}. Reached as
 * {@code client.wallet().segments()}.
 */
public final class WalletSegments {

    private final WalletInvoker invoker;

    WalletSegments(WalletInvoker invoker) {
        this.invoker = invoker;
    }

    /**
     * Customer groups ({@code GET /wallet/segments}).
     *
     * @param filters {@code programId}
     * @return the page
     */
    public WalletPage list(Map<String, ?> filters) {
        return new WalletPage(invoker.call("listSegments", Map.of(), filters, null, null));
    }

    /** @return the groups without filters */
    public WalletPage list() {
        return list(Map.of());
    }

    /**
     * Members of a group, cursor paged ({@code GET /wallet/segments/:segmentId/members}).
     *
     * @param segmentId the group id
     * @param filters {@code limit} (1-200), {@code cursor}
     * @return the page
     */
    public WalletPage listMembers(String segmentId, Map<String, ?> filters) {
        return new WalletPage(invoker.call("listSegmentMembers",
                WalletInvoker.path("segmentId", segmentId), filters, null, null));
    }

    /** Same as {@link #listMembers(String, Map)} without filters. */
    public WalletPage listMembers(String segmentId) {
        return listMembers(segmentId, Map.of());
    }

    /**
     * Adds customers to a manually managed group; row results {@code ADDED}, {@code ALREADY_MEMBER},
     * {@code NOT_FOUND} ({@code POST /wallet/segments/:segmentId/members}).
     *
     * @param segmentId the group id
     * @param request {@code endUserIds} (1-1000), {@code reason} (3-400 characters)
     * @param idempotencyKey required
     * @return the answer ({@code data})
     */
    public Map<String, Object> addMembers(String segmentId, Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("addSegmentMembers",
                WalletInvoker.path("segmentId", segmentId), null, request, idempotencyKey));
    }

    /**
     * Removes customers from a manually managed group; row results {@code REMOVED}, {@code NOT_MEMBER}
     * ({@code POST /wallet/segments/:segmentId/members/remove}).
     *
     * @param segmentId the group id
     * @param request {@code endUserIds} (1-1000), {@code reason} (3-400 characters)
     * @param idempotencyKey required
     * @return the answer ({@code data})
     */
    public Map<String, Object> removeMembers(String segmentId, Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("removeSegmentMembers",
                WalletInvoker.path("segmentId", segmentId), null, request, idempotencyKey));
    }
}
