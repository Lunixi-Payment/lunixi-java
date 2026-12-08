package com.lunixi.sdk.identity;

/**
 * The request of {@link IdentityAgentsClient#verify(IdentityAgentVerifyRequest)}
 * ({@code POST /api/v1/identity/agents/verify}).
 *
 * <pre>
 * IdentityAgentVerifyRequest.create("mcp", "order-42-attempt-1")
 *         .httpSignature(signature)
 *         .mandate(mandateId, "12500", "TRY")
 *         .subjectRef("customer-42")
 *         .consume(true);
 * </pre>
 *
 * <p>The only proof is an HTTP message signature; a bot-trust proof is not offered (the gateway refuses it with 400
 * {@code identity.agent_verify.proof_type_unsupported}). Without {@link #httpSignature} an empty {@code agentProof}
 * is sent and the answer carries classification {@code none}. {@link #toString()} prints no values.
 */
public final class IdentityAgentVerifyRequest {

    final String surface;
    final String idempotencyKey;
    IdentityAgentHttpSignature httpSignature;
    String mandateId;
    String amount;
    String currency;
    String subjectRef;
    String toolName;
    String productContext;
    String recipientRef;
    Boolean consume;

    private IdentityAgentVerifyRequest(String surface, String idempotencyKey) {
        this.surface = surface;
        this.idempotencyKey = idempotencyKey;
    }

    /**
     * @param surface        where the request reached you: {@code api} or {@code mcp}
     *                       ({@link IdentityAgentValues#SURFACES})
     * @param idempotencyKey 8-128 of {@code A-Z a-z 0-9 . _ : -}, sent in the body (not as an
     *                       {@code Idempotency-Key} header). The same key with the same request returns the first
     *                       answer ({@code replayed: true}); with another request it is 409
     *                       {@code identity.agent_verify.idempotency_conflict}.
     * @return a request without proof
     */
    public static IdentityAgentVerifyRequest create(String surface, String idempotencyKey) {
        return new IdentityAgentVerifyRequest(surface, idempotencyKey);
    }

    /**
     * @param httpSignature the forwarded HTTP message signature, or {@code null} for no proof
     * @return this request
     */
    public IdentityAgentVerifyRequest httpSignature(IdentityAgentHttpSignature httpSignature) {
        this.httpSignature = httpSignature;
        return this;
    }

    /**
     * @param mandateId the UUID of a mandate to check; needs {@link #amount(String)} and {@link #currency(String)}
     * @return this request
     */
    public IdentityAgentVerifyRequest mandateId(String mandateId) {
        this.mandateId = mandateId;
        return this;
    }

    /**
     * @param amount a positive canonical minor-unit string ({@code "12500"}); goes with {@link #currency(String)}
     * @return this request
     */
    public IdentityAgentVerifyRequest amount(String amount) {
        this.amount = amount;
        return this;
    }

    /**
     * @param currency an ISO 4217 code ({@code TRY}); goes with {@link #amount(String)}
     * @return this request
     */
    public IdentityAgentVerifyRequest currency(String currency) {
        this.currency = currency;
        return this;
    }

    /**
     * Sets the mandate, the amount and the currency together.
     *
     * @param mandateId the mandate UUID
     * @param amount    a positive canonical minor-unit string
     * @param currency  an ISO 4217 code
     * @return this request
     */
    public IdentityAgentVerifyRequest mandate(String mandateId, String amount, String currency) {
        return mandateId(mandateId).amount(amount).currency(currency);
    }

    /**
     * @param subjectRef your customer id (1-256 characters, no surrounding spaces), stored only as a keyed hash;
     *                   needed for a debit
     * @return this request
     */
    public IdentityAgentVerifyRequest subjectRef(String subjectRef) {
        this.subjectRef = subjectRef;
        return this;
    }

    /**
     * @param toolName your MCP tool or API operation name ({@code context.toolName}, 1-128 of
     *                 {@code A-Z a-z 0-9 . _ : / -})
     * @return this request
     */
    public IdentityAgentVerifyRequest toolName(String toolName) {
        this.toolName = toolName;
        return this;
    }

    /**
     * @param productContext {@code context.productContext}, one of {@link IdentityAgentValues#PRODUCT_CONTEXTS}
     * @return this request
     */
    public IdentityAgentVerifyRequest productContext(String productContext) {
        this.productContext = productContext;
        return this;
    }

    /**
     * @param recipientRef {@code context.recipientRef}: your recipient reference (1-256 characters, no surrounding
     *                     spaces), stored only as a keyed hash
     * @return this request
     */
    public IdentityAgentVerifyRequest recipientRef(String recipientRef) {
        this.recipientRef = recipientRef;
        return this;
    }

    /**
     * @param consume debit the mandate. The server does it only for a verified agent with {@code subjectRef} and a
     *                replay-protected signature, and says why not in {@code mandateConsumption.skippedReason}.
     * @return this request
     */
    public IdentityAgentVerifyRequest consume(boolean consume) {
        this.consume = consume;
        return this;
    }

    /** @return a description without values */
    @Override
    public String toString() {
        return "IdentityAgentVerifyRequest{…}";
    }
}
