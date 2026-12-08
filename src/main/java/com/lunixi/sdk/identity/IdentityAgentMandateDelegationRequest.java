package com.lunixi.sdk.identity;

/**
 * The request of {@link IdentityAgentMandatesClient#createDelegation(String, IdentityAgentMandateDelegationRequest)}
 * ({@code POST /api/v1/identity/agent-mandates/{mandateId}/delegations}): the delegated mandate's fields, the
 * delegating agent's HTTP message signature and an idempotency key.
 *
 * <pre>
 * IdentityAgentMandateDelegationRequest.create(
 *                 IdentityAgentMandateRequest.create("customer-42", "partner-agent.example")
 *                         .limits("10000", "50000", "TRY")
 *                         .validUntil(Instant.now().plus(Duration.ofDays(7))),
 *                 "delegation-42-0001")
 *         .httpSignature(delegatingAgentSignature);
 * </pre>
 *
 * <p>The mandate's issuer id is the publisher that receives the delegation. Constraints the server inherits from the
 * parent (count, lists, tools, actions, windows, confirmation threshold, body rule) may be left out; the money limits
 * follow the create rule. A delegated mandate takes no passkey confirmation. {@link #toString()} prints no values.
 */
public final class IdentityAgentMandateDelegationRequest {

    final IdentityAgentMandateRequest mandate;
    final String idempotencyKey;
    IdentityAgentHttpSignature httpSignature;

    private IdentityAgentMandateDelegationRequest(IdentityAgentMandateRequest mandate, String idempotencyKey) {
        this.mandate = mandate;
        this.idempotencyKey = idempotencyKey;
    }

    /**
     * @param mandate        the delegated mandate (its {@code confirmation} must not be set)
     * @param idempotencyKey 8-128 of {@code A-Z a-z 0-9 . _ : -}, sent in the body; the same key with the same request
     *                       returns the first delegated mandate ({@code replayed: true})
     * @return a request; set {@link #httpSignature(IdentityAgentHttpSignature)} before sending
     */
    public static IdentityAgentMandateDelegationRequest create(IdentityAgentMandateRequest mandate,
                                                               String idempotencyKey) {
        return new IdentityAgentMandateDelegationRequest(mandate, idempotencyKey);
    }

    /**
     * @param httpSignature required: the HTTP message signature of the delegating agent (the parent mandate's publisher),
     *                      forwarded as it reached your server; required, verified like {@code agents().verify} and
     *                      replay-protected
     * @return this request
     */
    public IdentityAgentMandateDelegationRequest httpSignature(IdentityAgentHttpSignature httpSignature) {
        this.httpSignature = httpSignature;
        return this;
    }

    /** @return a description without values */
    @Override
    public String toString() {
        return "IdentityAgentMandateDelegationRequest{…}";
    }
}
