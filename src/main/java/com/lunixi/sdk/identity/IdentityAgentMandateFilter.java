package com.lunixi.sdk.identity;

/**
 * The filters of {@link IdentityAgentMandatesClient#list(IdentityAgentMandateFilter)}.
 *
 * <pre>
 * client.identity().agentMandates().list(IdentityAgentMandateFilter.create().status("active").limit(50));
 * </pre>
 */
public final class IdentityAgentMandateFilter {

    Integer limit;
    String cursor;
    String status;
    String parentMandateId;

    private IdentityAgentMandateFilter() {
    }

    /** @return an empty filter: the newest mandates first */
    public static IdentityAgentMandateFilter create() {
        return new IdentityAgentMandateFilter();
    }

    /**
     * @param limit page size, 1-100
     * @return this filter
     */
    public IdentityAgentMandateFilter limit(int limit) {
        this.limit = limit;
        return this;
    }

    /**
     * @param cursor the previous page's {@code nextCursor}, sent back unchanged (at most 512 characters)
     * @return this filter
     */
    public IdentityAgentMandateFilter cursor(String cursor) {
        this.cursor = cursor;
        return this;
    }

    /**
     * @param status one of {@link IdentityAgentValues#MANDATE_STATUSES}
     * @return this filter
     */
    public IdentityAgentMandateFilter status(String status) {
        this.status = status;
        return this;
    }

    /**
     * @param parentMandateId only the direct delegated mandates of this mandate (a UUID)
     * @return this filter
     */
    public IdentityAgentMandateFilter parentMandateId(String parentMandateId) {
        this.parentMandateId = parentMandateId;
        return this;
    }

    IdentityAgentMandateFilter copy() {
        IdentityAgentMandateFilter copy = new IdentityAgentMandateFilter();
        copy.limit = limit;
        copy.cursor = cursor;
        copy.status = status;
        copy.parentMandateId = parentMandateId;
        return copy;
    }
}
