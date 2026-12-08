package com.lunixi.sdk.identity;

import java.util.ArrayList;
import java.util.List;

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
 *
 * // Two steps: hold the amount, run your tool, then commit (or release on failure).
 * IdentityAgentVerifyRequest.create("mcp", "order-42-attempt-1")
 *         .httpSignature(signature)
 *         .mandate(mandateId, "12500", "TRY")
 *         .subjectRef("customer-42")
 *         .action("transfer.fast")
 *         .argumentsDigest(IdentityAgentsClient.argumentsDigest(toolArguments))
 *         .reserve(true);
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
    String accountRef;
    Integer lookbackDays;
    String instrumentRef;
    String institutionRef;
    Boolean consume;
    Boolean reserve;
    Integer reserveTtlSeconds;
    String action;
    String argumentsDigest;
    String sessionToken;
    List<String> include;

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
     *                  unless {@link #action(String)} is given (an action that moves no money needs no amount)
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
     * @param accountRef {@code context.accountRef}: your reference of the account the action reads (1-256
     *                   characters, no surrounding spaces), checked against the data scope of the mandate's action;
     *                   stored only as a keyed hash
     * @return this request
     */
    public IdentityAgentVerifyRequest accountRef(String accountRef) {
        this.accountRef = accountRef;
        return this;
    }

    /**
     * @param lookbackDays {@code context.lookbackDays}: how many days back the action reads, 0-3660
     * @return this request
     */
    public IdentityAgentVerifyRequest lookbackDays(int lookbackDays) {
        this.lookbackDays = lookbackDays;
        return this;
    }

    /**
     * @param instrumentRef {@code context.instrumentRef}: your reference of the instrument (card, fund, …), checked
     *                      against the action's allow-list; same rule as {@link #recipientRef(String)}
     * @return this request
     */
    public IdentityAgentVerifyRequest instrumentRef(String instrumentRef) {
        this.instrumentRef = instrumentRef;
        return this;
    }

    /**
     * @param institutionRef {@code context.institutionRef}: your reference of the institution, checked against the
     *                       action's allow-list; same rule as {@link #recipientRef(String)}
     * @return this request
     */
    public IdentityAgentVerifyRequest institutionRef(String institutionRef) {
        this.institutionRef = institutionRef;
        return this;
    }

    /**
     * @param consume debit the mandate. The server does it only for a verified agent with {@code subjectRef} and a
     *                replay-protected signature, and says why not in {@code mandateConsumption.skippedReason}. Cannot
     *                be combined with {@link #reserve(boolean)}.
     * @return this request
     */
    public IdentityAgentVerifyRequest consume(boolean consume) {
        this.consume = consume;
        return this;
    }

    /**
     * @param reserve hold the amount (or the count) instead of debiting it. The answer's
     *                {@code mandateReservation.reservationId} is then committed with
     *                {@link IdentityAgentsClient#commitReservation} once your tool succeeded, or released with
     *                {@link IdentityAgentsClient#releaseReservation} when it failed; a hold that is neither is given
     *                back when it expires. Same conditions as a debit; cannot be combined with
     *                {@link #consume(boolean)}.
     * @return this request
     */
    public IdentityAgentVerifyRequest reserve(boolean reserve) {
        this.reserve = reserve;
        return this;
    }

    /**
     * @param reserveTtlSeconds how long the hold lives, 10-900 seconds (the server's default is 300); only with
     *                          {@code reserve(true)}
     * @return this request
     */
    public IdentityAgentVerifyRequest reserveTtlSeconds(int reserveTtlSeconds) {
        this.reserveTtlSeconds = reserveTtlSeconds;
        return this;
    }

    /**
     * @param action what the agent is about to do: an action code {@code <family>.<type>}
     *               ({@link IdentityAgentValues#ACTIONS}, e.g. {@code transfer.fast}) or {@code custom:<name>}
     * @return this request
     */
    public IdentityAgentVerifyRequest action(String action) {
        this.action = action;
        return this;
    }

    /**
     * @param argumentsDigest the digest of the exact tool arguments ({@code sha256:} and 64 lowercase hex), from
     *                        {@link IdentityAgentsClient#argumentsDigest(Object)}; a hold is bound to it
     * @return this request
     */
    public IdentityAgentVerifyRequest argumentsDigest(String argumentsDigest) {
        this.argumentsDigest = argumentsDigest;
        return this;
    }

    /**
     * @param sessionToken the agent session token the agent presented ({@code ags_} and 43 base64url characters,
     *                     from {@link IdentityAgentsClient#openSession}). The answer then carries {@code session}
     *                     ({@code status}, {@code binding}), and the mandate is not debited or held when the session is
     *                     not active ({@code session_not_active}) or the agent that signed this call did not open it
     *                     ({@code session_binding_mismatch}). A secret: {@link #toString()} never prints it.
     * @return this request
     */
    public IdentityAgentVerifyRequest sessionToken(String sessionToken) {
        this.sessionToken = sessionToken;
        return this;
    }

    /**
     * @param include optional answer blocks, values of {@link IdentityAgentValues#VERIFY_INCLUDE_VALUES}, each at most
     *                once:
     *                {@code trust} (the trust layers named separately: {@code publisher}, {@code session},
     *                {@code bodyBound}, {@code userConfirmed}, {@code history}; "verified" is not "trusted") and
     *                {@code agentHistory} (facts about the publisher at your account, not a score). {@code null} or
     *                empty sends nothing and the answer is unchanged.
     * @return this request
     */
    public IdentityAgentVerifyRequest include(List<String> include) {
        this.include = include == null ? null : new ArrayList<>(include);
        return this;
    }

    /** @return a description without values */
    @Override
    public String toString() {
        return "IdentityAgentVerifyRequest{…}";
    }
}
