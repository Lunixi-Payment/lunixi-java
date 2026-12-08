package com.lunixi.sdk.identity;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.regex.Pattern;

import com.lunixi.sdk.exception.ConfigurationException;

/**
 * The derived challenge of a reservation confirmation, checked on your side (the Node SDK's
 * {@code confirmation-challenge.js}): {@code contextDigest} is the lowercase hex SHA-256 of the UTF-8 canonical JSON
 * of {@code context} (the canonical JSON of {@link AgentArgumentsDigest}; the context holds only strings, null and the
 * integer {@code v}), and {@code challenge} is {@code base64url(SHA-256(serverNonce bytes (32) ‖ contextDigest bytes
 * (32)))} without padding.
 */
final class AgentConfirmationChallenge {

    static final String CONTEXT_TYPE = "agent_confirmation_context";
    static final int CONTEXT_VERSION = 1;

    private static final int NONCE_BYTES = 32;
    private static final Pattern SERVER_NONCE = Pattern.compile("^[A-Za-z0-9_-]{43}$");
    private static final Pattern CONTEXT_DIGEST = Pattern.compile("^[0-9a-f]{64}$");
    private static final Pattern CHALLENGE = Pattern.compile("^[A-Za-z0-9_-]{43}$");

    private AgentConfirmationChallenge() {
    }

    static String contextDigest(Map<String, ?> context) {
        if (context == null) {
            throw new ConfigurationException(
                    "confirmationContextDigest takes the context object of the challenge answer.");
        }
        byte[] canonical = AgentArgumentsDigest.canonical(context).getBytes(StandardCharsets.UTF_8);
        return HexFormat.of().formatHex(sha256(canonical));
    }

    static String derive(String serverNonce, String contextDigest) {
        byte[] nonce = nonce(serverNonce);
        if (nonce == null) {
            throw new ConfigurationException("serverNonce must be the base64url of 32 bytes.");
        }
        if (contextDigest == null || !CONTEXT_DIGEST.matcher(contextDigest).matches()) {
            throw new ConfigurationException("contextDigest must be 64 lowercase hex characters.");
        }
        return challengeOf(nonce, contextDigest);
    }

    static boolean verify(Map<String, ?> answer) {
        if (answer == null) {
            throw new ConfigurationException("verifyConfirmationChallenge takes the challenge answer "
                    + "{serverNonce, context, challenge, contextDigest?}.");
        }
        byte[] nonce = answer.get("serverNonce") instanceof String text ? nonce(text) : null;
        if (nonce == null || !(answer.get("context") instanceof Map<?, ?> context) || !verifiable(context)) {
            return false;
        }
        if (!(answer.get("challenge") instanceof String challenge) || !CHALLENGE.matcher(challenge).matches()) {
            return false;
        }
        boolean hasDigest = answer.containsKey("contextDigest");
        Object given = answer.get("contextDigest");
        if (hasDigest && !(given instanceof String text && CONTEXT_DIGEST.matcher(text).matches())) {
            return false;
        }
        String digest;
        try {
            digest = HexFormat.of().formatHex(sha256(AgentArgumentsDigest.canonical(context)
                    .getBytes(StandardCharsets.UTF_8)));
        } catch (ConfigurationException unsupported) {
            return false;
        }
        boolean digestMatches = !hasDigest || same(digest, (String) given);
        boolean challengeMatches = same(challengeOf(nonce, digest), challenge);
        return digestMatches & challengeMatches;
    }

    /** {@code typ} and {@code v} known, every other member a string or null. */
    private static boolean verifiable(Map<?, ?> context) {
        if (!CONTEXT_TYPE.equals(context.get("typ")) || !isVersion(context.get("v"))) {
            return false;
        }
        for (Map.Entry<?, ?> member : context.entrySet()) {
            if (!(member.getKey() instanceof String key)) {
                return false;
            }
            Object value = member.getValue();
            if (!"v".equals(key) && value != null && !(value instanceof String)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isVersion(Object value) {
        if (!(value instanceof Number number)) {
            return false;
        }
        try {
            return new BigDecimal(number.toString()).compareTo(BigDecimal.valueOf(CONTEXT_VERSION)) == 0;
        } catch (NumberFormatException notFinite) {
            return false;
        }
    }

    /** Strict unpadded base64url of exactly 32 bytes, or {@code null}. */
    private static byte[] nonce(String value) {
        if (value == null || !SERVER_NONCE.matcher(value).matches()) {
            return null;
        }
        byte[] decoded;
        try {
            decoded = Base64.getUrlDecoder().decode(value);
        } catch (IllegalArgumentException malformed) {
            return null;
        }
        if (decoded.length != NONCE_BYTES
                || !Base64.getUrlEncoder().withoutPadding().encodeToString(decoded).equals(value)) {
            return null;
        }
        return decoded;
    }

    private static String challengeOf(byte[] nonce, String contextDigest) {
        byte[] digest = HexFormat.of().parseHex(contextDigest);
        byte[] joined = new byte[nonce.length + digest.length];
        System.arraycopy(nonce, 0, joined, 0, nonce.length);
        System.arraycopy(digest, 0, joined, nonce.length, digest.length);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(sha256(joined));
    }

    /** Constant-time equality (the inputs are hashed to the same length first; the lengths are compared too). */
    private static boolean same(String left, String right) {
        byte[] a = sha256(left.getBytes(StandardCharsets.UTF_8));
        byte[] b = sha256(right.getBytes(StandardCharsets.UTF_8));
        boolean sameDigest = MessageDigest.isEqual(a, b);
        boolean sameLength = left.length() == right.length();
        return sameDigest && sameLength;
    }

    private static byte[] sha256(byte[] bytes) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(bytes);
        } catch (NoSuchAlgorithmException missing) {
            throw new IllegalStateException("SHA-256 is not available in this Java runtime.", missing);
        }
    }
}
