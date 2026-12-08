package com.lunixi.sdk.identity;

/**
 * The request of {@link IdentityAgentMandatesClient#revokeAll(IdentityAgentMandateRevokeAllRequest)}
 * ({@code POST /api/v1/identity/agent-mandates/revoke-all}): exactly one of {@link #subjectRef(String)} and
 * {@link #issuerId(String)}.
 *
 * <pre>
 * IdentityAgentMandateRevokeAllRequest.create().subjectRef("customer-42").reason("customer_request");
 * IdentityAgentMandateRevokeAllRequest.create().issuerId("agent.example");
 * </pre>
 *
 * <p>{@link #toString()} prints no values.
 */
public final class IdentityAgentMandateRevokeAllRequest {

    String subjectRef;
    String issuerId;
    String reason;

    private IdentityAgentMandateRevokeAllRequest() {
    }

    /** @return an empty request: give exactly one selector */
    public static IdentityAgentMandateRevokeAllRequest create() {
        return new IdentityAgentMandateRevokeAllRequest();
    }

    /**
     * @param subjectRef your customer id (1-256 characters, no surrounding spaces): every mandate of that customer;
     *                   never stored raw
     * @return this request
     */
    public IdentityAgentMandateRevokeAllRequest subjectRef(String subjectRef) {
        this.subjectRef = subjectRef;
        return this;
    }

    /**
     * @param issuerId an agent publisher (1-128 of {@code A-Z a-z 0-9 . _ : / @ -}): every mandate granted to that
     *                 publisher's agent
     * @return this request
     */
    public IdentityAgentMandateRevokeAllRequest issuerId(String issuerId) {
        this.issuerId = issuerId;
        return this;
    }

    /**
     * @param reason the reason (at most 256 characters), or {@code null}
     * @return this request
     */
    public IdentityAgentMandateRevokeAllRequest reason(String reason) {
        this.reason = reason;
        return this;
    }

    /** @return a description without values */
    @Override
    public String toString() {
        return "IdentityAgentMandateRevokeAllRequest{…}";
    }
}
