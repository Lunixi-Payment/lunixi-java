package com.lunixi.sdk.identity;

/**
 * The filters of {@link IdentityAgentMandatesClient#listSessions(String, IdentityAgentSessionFilter)}.
 *
 * <pre>
 * client.identity().agentMandates().listSessions(mandateId,
 *         IdentityAgentSessionFilter.create().status("active").limit(50));
 * </pre>
 */
public final class IdentityAgentSessionFilter {

    Integer limit;
    String cursor;
    String status;

    private IdentityAgentSessionFilter() {
    }

    /** @return an empty filter: the newest sessions first */
    public static IdentityAgentSessionFilter create() {
        return new IdentityAgentSessionFilter();
    }

    /**
     * @param limit page size, 1-100 (the server's default is 25)
     * @return this filter
     */
    public IdentityAgentSessionFilter limit(int limit) {
        this.limit = limit;
        return this;
    }

    /**
     * @param cursor the previous page's {@code nextCursor}, sent back unchanged (at most 512 characters)
     * @return this filter
     */
    public IdentityAgentSessionFilter cursor(String cursor) {
        this.cursor = cursor;
        return this;
    }

    /**
     * @param status {@code active}, {@code ended} or {@code expired} ({@link IdentityAgentValues#SESSION_STATUSES};
     *               an active session past its expiry reads {@code expired})
     * @return this filter
     */
    public IdentityAgentSessionFilter status(String status) {
        this.status = status;
        return this;
    }
}
