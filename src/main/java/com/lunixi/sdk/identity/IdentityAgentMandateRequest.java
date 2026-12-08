package com.lunixi.sdk.identity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * The request of {@link IdentityAgentMandatesClient#create(IdentityAgentMandateRequest)}
 * ({@code POST /api/v1/identity/agent-mandates}).
 *
 * <pre>
 * IdentityAgentMandateRequest.create("customer-42", "agent.example")
 *         .limits("50000", "200000", "TRY")
 *         .validUntil(Instant.now().plus(Duration.ofDays(30)));
 *
 * // Scoped to actions, tools and time windows:
 * IdentityAgentMandateRequest.create("customer-42", "agent.example")
 *         .limits("50000", "200000", "TRY")
 *         .actions(List.of(IdentityAgentMandateAction.create("transfer.fast").perTransactionMax("25000")))
 *         .tools(List.of("create_transfer"))
 *         .audience("mcp.example.com")
 *         .velocity(List.of(IdentityAgentMandateVelocity.create(86_400).maxCount(5)))
 *         .confirmationAbove("20000")
 *         .validUntil(Instant.now().plus(Duration.ofDays(30)));
 * </pre>
 *
 * <p>With the user's confirmation: send the request to
 * {@link IdentityAgentMandatesClient#createConfirmationChallenge(IdentityAgentMandateRequest)}, run the passkey
 * prompt on your page with the returned challenge, then send the same request again with
 * {@link #confirmation(IdentityAgentConfirmation)}. The created mandate then reads {@code userConfirmation}
 * {@code {method: "passkey", confirmed: true, confirmedAt, credentialIdHash}}.
 *
 * <p>A mandate is granted to the publisher's agent ({@code agent.issuerId}); an agent actor cannot be named (the
 * server refuses {@code agent.actorId}). The subject is always your own customer id ({@code subject.type} {@code account}); it is stored only as a keyed
 * hash. {@link #toString()} prints no values.
 */
public final class IdentityAgentMandateRequest {

    final String subjectId;
    final String issuerId;
    String perTransactionMax;
    String totalMax;
    String currency;
    Integer maxCount;
    List<String> productContexts;
    List<String> recipientRefs;
    boolean scope;
    Instant validFrom;
    Instant validUntil;
    List<IdentityAgentMandateAction> actions;
    List<String> tools;
    String audience;
    List<IdentityAgentMandateVelocity> velocity;
    String confirmationAbove;
    Boolean requireBodyBound;
    Boolean delegationAllowed;
    Integer delegationMaxDepth;
    IdentityAgentConfirmation confirmation;

    private IdentityAgentMandateRequest(String subjectId, String issuerId) {
        this.subjectId = subjectId;
        this.issuerId = issuerId;
    }

    /**
     * @param subjectId your customer id ({@code subject.id}, 1-256 characters, no surrounding spaces)
     * @param issuerId  the agent issuer id ({@code agent.issuerId}, 1-128 of {@code A-Z a-z 0-9 . _ : / @ -})
     * @return a request without limits (they may stay out only when {@link #actions} lists catalog codes alone, a
     *         no-money mandate; then {@code confirmationAbove} and {@code velocity[].maxAmount} are refused)
     */
    public static IdentityAgentMandateRequest create(String subjectId, String issuerId) {
        return new IdentityAgentMandateRequest(subjectId, issuerId);
    }

    /**
     * @param perTransactionMax the most one payment may use: a positive canonical minor-unit string
     * @param totalMax          the most all payments may use together; {@code perTransactionMax} cannot exceed it
     * @param currency          an ISO 4217 code ({@code TRY})
     * @return this request
     */
    public IdentityAgentMandateRequest limits(String perTransactionMax, String totalMax, String currency) {
        this.perTransactionMax = perTransactionMax;
        this.totalMax = totalMax;
        this.currency = currency;
        return this;
    }

    /**
     * @param maxCount the most uses, 1-1,000,000
     * @return this request
     */
    public IdentityAgentMandateRequest maxCount(int maxCount) {
        this.maxCount = maxCount;
        return this;
    }

    /**
     * @param productContexts allowed product contexts ({@link IdentityAgentValues#PRODUCT_CONTEXTS})
     * @return this request
     */
    public IdentityAgentMandateRequest productContexts(List<String> productContexts) {
        this.productContexts = productContexts == null ? null : new ArrayList<>(productContexts);
        this.scope = true;
        return this;
    }

    /**
     * @param recipientRefs allowed recipient references (at most 50), stored only as keyed hashes
     * @return this request
     */
    public IdentityAgentMandateRequest recipientRefs(List<String> recipientRefs) {
        this.recipientRefs = recipientRefs == null ? null : new ArrayList<>(recipientRefs);
        this.scope = true;
        return this;
    }

    /**
     * @param validFrom start of validity; the server's default is now
     * @return this request
     */
    public IdentityAgentMandateRequest validFrom(Instant validFrom) {
        this.validFrom = validFrom;
        return this;
    }

    /**
     * @param validUntil end of validity, at most 366 days after the start (required)
     * @return this request
     */
    public IdentityAgentMandateRequest validUntil(Instant validUntil) {
        this.validUntil = validUntil;
        return this;
    }

    /**
     * @param actions the allowed actions (1-50, each code once); when given, only these actions are covered
     * @return this request
     */
    public IdentityAgentMandateRequest actions(List<IdentityAgentMandateAction> actions) {
        this.actions = actions == null ? null : new ArrayList<>(actions);
        return this;
    }

    /**
     * @param tools the allowed tool names (1-50, each 1-128 of {@code A-Z a-z 0-9 . _ : / -}), compared with
     *              {@code context.toolName} of {@code agents().verify}
     * @return this request
     */
    public IdentityAgentMandateRequest tools(List<String> tools) {
        this.tools = tools == null ? null : new ArrayList<>(tools);
        return this;
    }

    /**
     * @param audience the host the mandate is valid for (the authority the agent's request reached, at most 260
     *                 characters)
     * @return this request
     */
    public IdentityAgentMandateRequest audience(String audience) {
        this.audience = audience;
        return this;
    }

    /**
     * @param velocity limits per time window (1-5 rules, one per window)
     * @return this request
     */
    public IdentityAgentMandateRequest velocity(List<IdentityAgentMandateVelocity> velocity) {
        this.velocity = velocity == null ? null : new ArrayList<>(velocity);
        return this;
    }

    /**
     * @param confirmationAbove above this amount the evidence carries "user confirmation required": a non-negative
     *                          canonical minor-unit string ({@code "0"} for every amount)
     * @return this request
     */
    public IdentityAgentMandateRequest confirmationAbove(String confirmationAbove) {
        this.confirmationAbove = confirmationAbove;
        return this;
    }

    /**
     * @param requireBodyBound {@code integrity.requireBodyBound}: when true, a call whose agent signature does not cover
     *                         the request body is neither debited nor held (reason {@code body_not_bound}); an action's
     *                         {@link IdentityAgentMandateAction#requireBodyBound(boolean)} overrides it
     * @return this request
     */
    public IdentityAgentMandateRequest integrity(boolean requireBodyBound) {
        this.requireBodyBound = requireBodyBound;
        return this;
    }

    /**
     * {@code delegation: {allowed: false}}: the mandate's agent may not create delegated mandates (the default when
     * not called is no {@code delegation} at all, which means the same).
     *
     * @return this request
     */
    public IdentityAgentMandateRequest noDelegation() {
        this.delegationAllowed = false;
        this.delegationMaxDepth = null;
        return this;
    }

    /**
     * {@code delegation: {allowed: true, maxDepth}}: the mandate's agent may let another publisher's agent act under
     * a narrower delegated mandate ({@link IdentityAgentMandatesClient#createDelegation}).
     *
     * @param maxDepth the deepest the chain may grow (the root mandate is depth 0), 1-3
     * @return this request
     */
    public IdentityAgentMandateRequest delegation(int maxDepth) {
        this.delegationAllowed = true;
        this.delegationMaxDepth = maxDepth;
        return this;
    }

    /**
     * @param confirmation the passkey assertion for the challenge of
     *                     {@link IdentityAgentMandatesClient#createConfirmationChallenge(IdentityAgentMandateRequest)};
     *                     not sent by that call itself
     * @return this request
     */
    public IdentityAgentMandateRequest confirmation(IdentityAgentConfirmation confirmation) {
        this.confirmation = confirmation;
        return this;
    }

    /** @return a description without values */
    @Override
    public String toString() {
        return "IdentityAgentMandateRequest{…}";
    }
}
