package com.lunixi.sdk.identity;

/**
 * The request of {@link IdentityAgentMandatesClient#search(IdentityAgentMandateSearchRequest)}
 * ({@code POST /api/v1/identity/agent-mandates/search}): the mandates of one customer.
 *
 * <pre>
 * IdentityAgentMandateSearchRequest.create("customer-42").status("active").limit(50);
 * </pre>
 *
 * <p>The customer id travels in the request body, never in a URL. {@link #toString()} prints no values.
 */
public final class IdentityAgentMandateSearchRequest {

    String subjectRef;
    String status;
    String issuerId;
    Integer limit;
    String cursor;

    private IdentityAgentMandateSearchRequest(String subjectRef) {
        this.subjectRef = subjectRef;
    }

    /**
     * @param subjectRef your customer id (required, 1-256 characters, no surrounding spaces); not stored by Lunixi
     * @return a request for that customer's mandates
     */
    public static IdentityAgentMandateSearchRequest create(String subjectRef) {
        return new IdentityAgentMandateSearchRequest(subjectRef);
    }

    /**
     * @param status one of {@link IdentityAgentValues#MANDATE_STATUSES}, or {@code null}
     * @return this request
     */
    public IdentityAgentMandateSearchRequest status(String status) {
        this.status = status;
        return this;
    }

    /**
     * @param issuerId only the mandates granted to this agent publisher, or {@code null}
     * @return this request
     */
    public IdentityAgentMandateSearchRequest issuerId(String issuerId) {
        this.issuerId = issuerId;
        return this;
    }

    /**
     * @param limit the page size (1-100), or {@code null}
     * @return this request
     */
    public IdentityAgentMandateSearchRequest limit(Integer limit) {
        this.limit = limit;
        return this;
    }

    /**
     * @param cursor the previous page's {@code nextCursor}, sent back with the same request, or {@code null}
     * @return this request
     */
    public IdentityAgentMandateSearchRequest cursor(String cursor) {
        this.cursor = cursor;
        return this;
    }

    /** @return a description without values */
    @Override
    public String toString() {
        return "IdentityAgentMandateSearchRequest{…}";
    }
}
