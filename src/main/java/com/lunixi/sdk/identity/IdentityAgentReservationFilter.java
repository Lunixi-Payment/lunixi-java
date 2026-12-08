package com.lunixi.sdk.identity;

/**
 * The filters of {@link IdentityAgentMandatesClient#listReservations(String, IdentityAgentReservationFilter)}.
 *
 * <pre>
 * client.identity().agentMandates().listReservations(mandateId,
 *         IdentityAgentReservationFilter.create().status("reserved").limit(50));
 * </pre>
 */
public final class IdentityAgentReservationFilter {

    Integer limit;
    String cursor;
    String status;

    private IdentityAgentReservationFilter() {
    }

    /** @return an empty filter: the newest holds first */
    public static IdentityAgentReservationFilter create() {
        return new IdentityAgentReservationFilter();
    }

    /**
     * @param limit page size, 1-100
     * @return this filter
     */
    public IdentityAgentReservationFilter limit(int limit) {
        this.limit = limit;
        return this;
    }

    /**
     * @param cursor the previous page's {@code nextCursor}, sent back unchanged (at most 512 characters)
     * @return this filter
     */
    public IdentityAgentReservationFilter cursor(String cursor) {
        this.cursor = cursor;
        return this;
    }

    /**
     * @param status {@code reserved}, {@code committed}, {@code released} or {@code expired} (the first four of
     *               {@link IdentityAgentValues#RESERVATION_STATUSES})
     * @return this filter
     */
    public IdentityAgentReservationFilter status(String status) {
        this.status = status;
        return this;
    }
}
