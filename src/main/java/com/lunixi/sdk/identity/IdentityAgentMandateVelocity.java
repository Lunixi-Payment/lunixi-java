package com.lunixi.sdk.identity;

/**
 * A limit per time window of a mandate ({@code velocity[]} of {@code agentMandates.create}, at most 5, one per
 * window): the most amount and / or uses within any {@code windowSeconds}.
 *
 * <pre>
 * IdentityAgentMandateVelocity.create(86_400).maxAmount("100000").maxCount(10);
 * </pre>
 *
 * <p>At least one of {@link #maxAmount} and {@link #maxCount} is required. {@link #toString()} prints no values.
 */
public final class IdentityAgentMandateVelocity {

    final int windowSeconds;
    String maxAmount;
    Integer maxCount;

    private IdentityAgentMandateVelocity(int windowSeconds) {
        this.windowSeconds = windowSeconds;
    }

    /**
     * @param windowSeconds the sliding window, 60-2,678,400 seconds (31 days)
     * @return a rule without limits
     */
    public static IdentityAgentMandateVelocity create(int windowSeconds) {
        return new IdentityAgentMandateVelocity(windowSeconds);
    }

    /**
     * @param maxAmount the most amount per window: a positive canonical minor-unit string in the mandate currency
     * @return this rule
     */
    public IdentityAgentMandateVelocity maxAmount(String maxAmount) {
        this.maxAmount = maxAmount;
        return this;
    }

    /**
     * @param maxCount the most uses per window, 1-1,000,000
     * @return this rule
     */
    public IdentityAgentMandateVelocity maxCount(int maxCount) {
        this.maxCount = maxCount;
        return this;
    }

    /** @return a description without values */
    @Override
    public String toString() {
        return "IdentityAgentMandateVelocity{…}";
    }
}
