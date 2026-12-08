package com.lunixi.sdk.identity;

/**
 * The user's confirmation of an agent mandate or of a held amount: the passkey assertion your page received from
 * {@code navigator.credentials.get()}, sent as {@code confirmation} of
 * {@link IdentityAgentMandateRequest#confirmation(IdentityAgentConfirmation)} and
 * {@link IdentityAgentReservationCommit#confirmation(IdentityAgentConfirmation)}.
 *
 * <pre>
 * IdentityAgentConfirmation.webauthn(challengeId, credentialId, clientDataJSON, authenticatorData, signature);
 * </pre>
 *
 * <p>{@code type} is always {@code webauthn}. Every value except the challenge id is base64url without padding
 * (the bytes of {@code rawId}, {@code response.clientDataJSON}, {@code response.authenticatorData} and
 * {@code response.signature}). The SDK checks the shape and sizes only; Lunixi verifies the signature against the
 * key registered with {@link IdentityAgentConfirmationKeysClient#register(IdentityAgentConfirmationKeyRequest)}.
 * {@link #toString()} prints no values.
 */
public final class IdentityAgentConfirmation {

    final String challengeId;
    final String credentialId;
    final String clientDataJSON;
    final String authenticatorData;
    final String signature;

    private IdentityAgentConfirmation(String challengeId, String credentialId, String clientDataJSON,
                                      String authenticatorData, String signature) {
        this.challengeId = challengeId;
        this.credentialId = credentialId;
        this.clientDataJSON = clientDataJSON;
        this.authenticatorData = authenticatorData;
        this.signature = signature;
    }

    /**
     * @param challengeId       {@code challengeId} of the challenge (a UUID; single use, valid for 5 minutes)
     * @param credentialId      the credential's {@code rawId}, base64url (at most 1364 characters)
     * @param clientDataJSON    {@code response.clientDataJSON}, base64url (at most 4096 characters)
     * @param authenticatorData {@code response.authenticatorData}, base64url (at most 2048 characters)
     * @param signature         {@code response.signature}, base64url (at most 1024 characters)
     * @return the assertion
     */
    public static IdentityAgentConfirmation webauthn(String challengeId, String credentialId, String clientDataJSON,
                                                     String authenticatorData, String signature) {
        return new IdentityAgentConfirmation(challengeId, credentialId, clientDataJSON, authenticatorData, signature);
    }

    /** @return a description without values */
    @Override
    public String toString() {
        return "IdentityAgentConfirmation{…}";
    }
}
