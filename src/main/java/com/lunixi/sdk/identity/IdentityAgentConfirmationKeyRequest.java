package com.lunixi.sdk.identity;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The request of {@link IdentityAgentConfirmationKeysClient#register(IdentityAgentConfirmationKeyRequest)}
 * ({@code POST /api/v1/identity/agent-confirmation-keys}): the public key of a passkey your user created on your
 * domain.
 *
 * <pre>
 * IdentityAgentConfirmationKeyRequest.create("customer-42", credentialId,
 *         Map.of("kty", "EC", "crv", "P-256", "x", x, "y", y), "ES256", "shop.example.com");
 * </pre>
 *
 * <p>The subject is your own customer id ({@code subject.type} {@code account}), the same one the mandate names; it
 * is stored only as a keyed hash, as is the credential id. {@link #toString()} prints no values.
 */
public final class IdentityAgentConfirmationKeyRequest {

    final String subjectId;
    final String credentialId;
    final Map<String, Object> publicKey;
    final String algorithm;
    final String rpId;

    private IdentityAgentConfirmationKeyRequest(String subjectId, String credentialId, Map<String, ?> publicKey,
                                                String algorithm, String rpId) {
        this.subjectId = subjectId;
        this.credentialId = credentialId;
        this.publicKey = publicKey == null ? null : new LinkedHashMap<>(publicKey);
        this.algorithm = algorithm;
        this.rpId = rpId;
    }

    /**
     * @param subjectId    your customer id ({@code subject.id}, 1-256 characters, no surrounding spaces)
     * @param credentialId the credential's {@code rawId}, base64url (at most 1364 characters)
     * @param publicKey    the public key as a JWK: {@code kty} ({@code EC}, {@code RSA}, {@code OKP}) and the members
     *                     of {@link IdentityRoutes#AGENT_CONFIRMATION_KEY_PUBLIC_KEY_FIELDS} matching the algorithm
     *                     (ES256: {@code EC} {@code P-256} with {@code x}, {@code y}; RS256: {@code RSA} with
     *                     {@code n}, {@code e}; EdDSA: {@code OKP} {@code Ed25519} with {@code x}); a private member
     *                     is refused
     * @param algorithm    one of {@link IdentityAgentValues#CONFIRMATION_ALGORITHMS}
     * @param rpId         the domain the passkey is bound to; one of your registered domains (at most 253 characters)
     * @return the request
     */
    public static IdentityAgentConfirmationKeyRequest create(String subjectId, String credentialId,
                                                             Map<String, ?> publicKey, String algorithm,
                                                             String rpId) {
        return new IdentityAgentConfirmationKeyRequest(subjectId, credentialId, publicKey, algorithm, rpId);
    }

    /** @return a description without values */
    @Override
    public String toString() {
        return "IdentityAgentConfirmationKeyRequest{…}";
    }
}
