package com.lunixi.sdk.identity;

/**
 * The request of {@link IdentityAgentsClient#commitReservation(String, IdentityAgentReservationCommit)}
 * ({@code POST /api/v1/identity/agents/reservations/{reservationId}/commit}).
 *
 * <pre>
 * IdentityAgentReservationCommit.create("commit-42-attempt-1")
 *         .amount("12500")
 *         .argumentsDigest(digest)
 *         // When the mandate asks for the user's confirmation of this hold:
 *         .confirmation(IdentityAgentConfirmation.webauthn(challengeId, credentialId, clientDataJSON,
 *                 authenticatorData, signature));
 * </pre>
 *
 * <p>{@code amount} and {@code argumentsDigest} must be the ones the hold was made with (leave the amount out for an
 * action that moves no money). When the hold needs the user's confirmation, a commit without {@code confirmation}
 * answers {@code outcome} {@code confirmation_required} and the hold stays open; an assertion that does not verify
 * answers {@code confirmation_invalid} with {@code confirmationReason}. {@link #toString()} prints no values.
 */
public final class IdentityAgentReservationCommit {

    final String idempotencyKey;
    String amount;
    String argumentsDigest;
    IdentityAgentConfirmation confirmation;

    private IdentityAgentReservationCommit(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    /**
     * @param idempotencyKey 8-128 of {@code A-Z a-z 0-9 . _ : -}, sent in the body; the same key returns the first
     *                       answer
     * @return a commit without amount or digest
     */
    public static IdentityAgentReservationCommit create(String idempotencyKey) {
        return new IdentityAgentReservationCommit(idempotencyKey);
    }

    /**
     * @param amount the held amount: a positive canonical minor-unit string ({@code "12500"})
     * @return this request
     */
    public IdentityAgentReservationCommit amount(String amount) {
        this.amount = amount;
        return this;
    }

    /**
     * @param argumentsDigest the digest the hold was made with ({@code sha256:} and 64 lowercase hex)
     * @return this request
     */
    public IdentityAgentReservationCommit argumentsDigest(String argumentsDigest) {
        this.argumentsDigest = argumentsDigest;
        return this;
    }

    /**
     * @param confirmation the passkey assertion for the challenge of
     *                     {@link IdentityAgentsClient#createReservationConfirmationChallenge(String)}
     * @return this request
     */
    public IdentityAgentReservationCommit confirmation(IdentityAgentConfirmation confirmation) {
        this.confirmation = confirmation;
        return this;
    }

    /** @return a description without values */
    @Override
    public String toString() {
        return "IdentityAgentReservationCommit{…}";
    }
}
