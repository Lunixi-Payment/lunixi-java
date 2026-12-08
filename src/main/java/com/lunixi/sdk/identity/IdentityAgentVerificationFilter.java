package com.lunixi.sdk.identity;

import java.time.Instant;

/**
 * The filters of {@link IdentityAgentsClient#listVerifications(IdentityAgentVerificationFilter)}.
 *
 * <pre>
 * client.identity().agents().listVerifications(IdentityAgentVerificationFilter.create()
 *         .recommendation("deny").createdFrom(Instant.parse("2026-12-01T00:00:00Z")).limit(50));
 * </pre>
 */
public final class IdentityAgentVerificationFilter {

    Integer limit;
    String cursor;
    String classification;
    String mandateId;
    String action;
    String recommendation;
    String sessionId;
    Instant createdFrom;
    Instant createdTo;

    private IdentityAgentVerificationFilter() {
    }

    /** @return an empty filter: the newest verifications first */
    public static IdentityAgentVerificationFilter create() {
        return new IdentityAgentVerificationFilter();
    }

    /**
     * @param limit page size, 1-100 (the server's default is 25)
     * @return this filter
     */
    public IdentityAgentVerificationFilter limit(int limit) {
        this.limit = limit;
        return this;
    }

    /**
     * @param cursor the previous page's {@code nextCursor}, sent back unchanged (at most 512 characters)
     * @return this filter
     */
    public IdentityAgentVerificationFilter cursor(String cursor) {
        this.cursor = cursor;
        return this;
    }

    /**
     * @param classification one of {@link IdentityAgentValues#CLASSIFICATIONS}
     * @return this filter
     */
    public IdentityAgentVerificationFilter classification(String classification) {
        this.classification = classification;
        return this;
    }

    /**
     * @param mandateId a mandate UUID
     * @return this filter
     */
    public IdentityAgentVerificationFilter mandateId(String mandateId) {
        this.mandateId = mandateId;
        return this;
    }

    /**
     * @param action an action code ({@link IdentityAgentValues#isActionCode(String)})
     * @return this filter
     */
    public IdentityAgentVerificationFilter action(String action) {
        this.action = action;
        return this;
    }

    /**
     * @param recommendation one of {@link IdentityAgentValues#RECOMMENDATION_DECISIONS}; only verifications made
     *                       after you chose a policy carry one
     * @return this filter
     */
    public IdentityAgentVerificationFilter recommendation(String recommendation) {
        this.recommendation = recommendation;
        return this;
    }

    /**
     * @param sessionId an agent session UUID: the verification that opened the session and those made with its token
     * @return this filter
     */
    public IdentityAgentVerificationFilter sessionId(String sessionId) {
        this.sessionId = sessionId;
        return this;
    }

    /**
     * @param createdFrom created at or after this instant
     * @return this filter
     */
    public IdentityAgentVerificationFilter createdFrom(Instant createdFrom) {
        this.createdFrom = createdFrom;
        return this;
    }

    /**
     * @param createdTo created at or before this instant
     * @return this filter
     */
    public IdentityAgentVerificationFilter createdTo(Instant createdTo) {
        this.createdTo = createdTo;
        return this;
    }
}
