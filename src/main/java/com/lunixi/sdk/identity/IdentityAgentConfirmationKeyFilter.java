package com.lunixi.sdk.identity;

/**
 * The request of {@link IdentityAgentConfirmationKeysClient#list(IdentityAgentConfirmationKeyFilter)}
 * ({@code POST /api/v1/identity/agent-confirmation-keys/query}). The subject travels in the body, not in the URL.
 *
 * <pre>
 * IdentityAgentConfirmationKeyFilter.create("customer-42").status("active").limit(20);
 * </pre>
 *
 * <p>{@link #toString()} prints no values.
 */
public final class IdentityAgentConfirmationKeyFilter {

    final String subjectId;
    String status;
    Integer limit;
    String cursor;

    private IdentityAgentConfirmationKeyFilter(String subjectId) {
        this.subjectId = subjectId;
    }

    /**
     * @param subjectId your customer id ({@code subject.id}, 1-256 characters, no surrounding spaces)
     * @return the newest keys of that customer first
     */
    public static IdentityAgentConfirmationKeyFilter create(String subjectId) {
        return new IdentityAgentConfirmationKeyFilter(subjectId);
    }

    /**
     * @param status one of {@link IdentityAgentValues#CONFIRMATION_KEY_STATUSES}
     * @return this filter
     */
    public IdentityAgentConfirmationKeyFilter status(String status) {
        this.status = status;
        return this;
    }

    /**
     * @param limit page size, 1-100
     * @return this filter
     */
    public IdentityAgentConfirmationKeyFilter limit(int limit) {
        this.limit = limit;
        return this;
    }

    /**
     * @param cursor the previous page's {@code nextCursor}, sent back unchanged (at most 512 characters)
     * @return this filter
     */
    public IdentityAgentConfirmationKeyFilter cursor(String cursor) {
        this.cursor = cursor;
        return this;
    }

    /** @return a description without values */
    @Override
    public String toString() {
        return "IdentityAgentConfirmationKeyFilter{…}";
    }
}
