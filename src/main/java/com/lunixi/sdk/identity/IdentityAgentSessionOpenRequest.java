package com.lunixi.sdk.identity;

/**
 * The request of {@link IdentityAgentsClient#openSession(IdentityAgentSessionOpenRequest)}
 * ({@code POST /api/v1/identity/agents/sessions}): the agent logs in with the user's mandate instead of the user's
 * password.
 *
 * <pre>
 * IdentityAgentSessionOpenRequest.create("mcp", mandateId, "customer-42", "login-42-0001")
 *         .httpSignature(signature)
 *         .ttlSeconds(900)
 *         .idleTimeoutSeconds(300)
 *         .toolName("login");
 * </pre>
 *
 * <p>Without {@link #httpSignature} an empty {@code agentProof} is sent and the session is not opened (a
 * replay-protected signature is needed). {@link #toString()} prints no values.
 */
public final class IdentityAgentSessionOpenRequest {

    final String surface;
    final String mandateId;
    final String subjectRef;
    final String idempotencyKey;
    IdentityAgentHttpSignature httpSignature;
    Integer ttlSeconds;
    Integer idleTimeoutSeconds;
    String toolName;

    private IdentityAgentSessionOpenRequest(String surface, String mandateId, String subjectRef,
                                            String idempotencyKey) {
        this.surface = surface;
        this.mandateId = mandateId;
        this.subjectRef = subjectRef;
        this.idempotencyKey = idempotencyKey;
    }

    /**
     * @param surface        where the login reached you: {@code api} or {@code mcp}
     *                       ({@link IdentityAgentValues#SURFACES})
     * @param mandateId      the UUID of a mandate created with action catalog version 2 or later that allows
     *                       {@code auth.login}
     * @param subjectRef     your customer id (1-256 characters, no surrounding spaces); it must match the mandate's
     *                       subject and is stored only as a keyed hash
     * @param idempotencyKey 8-128 of {@code A-Z a-z 0-9 . _ : -}, sent in the body. The same key returns the same
     *                       session without the token ({@code tokenReturned} false, {@code replayed} true).
     * @return a request without proof
     */
    public static IdentityAgentSessionOpenRequest create(String surface, String mandateId, String subjectRef,
                                                         String idempotencyKey) {
        return new IdentityAgentSessionOpenRequest(surface, mandateId, subjectRef, idempotencyKey);
    }

    /**
     * @param httpSignature the forwarded HTTP message signature of the agent's login request, or {@code null}
     * @return this request
     */
    public IdentityAgentSessionOpenRequest httpSignature(IdentityAgentHttpSignature httpSignature) {
        this.httpSignature = httpSignature;
        return this;
    }

    /**
     * @param ttlSeconds the life of the session, 60-86400 seconds (the server's default is 900); never past the
     *                   mandate's {@code validUntil}
     * @return this request
     */
    public IdentityAgentSessionOpenRequest ttlSeconds(int ttlSeconds) {
        this.ttlSeconds = ttlSeconds;
        return this;
    }

    /**
     * @param idleTimeoutSeconds the idle limit, 60-3600 seconds, renewed on every valid use (none by default)
     * @return this request
     */
    public IdentityAgentSessionOpenRequest idleTimeoutSeconds(int idleTimeoutSeconds) {
        this.idleTimeoutSeconds = idleTimeoutSeconds;
        return this;
    }

    /**
     * @param toolName your MCP tool or API operation name ({@code context.toolName}, 1-128 of
     *                 {@code A-Z a-z 0-9 . _ : / -})
     * @return this request
     */
    public IdentityAgentSessionOpenRequest toolName(String toolName) {
        this.toolName = toolName;
        return this;
    }

    /** @return a description without values */
    @Override
    public String toString() {
        return "IdentityAgentSessionOpenRequest{…}";
    }
}
