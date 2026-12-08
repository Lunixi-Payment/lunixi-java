package com.lunixi.sdk.identity;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.exception.LunixiApiException;
import com.lunixi.sdk.http.Envelope;

/**
 * Request checks of the agent routes ({@code agents().verify}, {@code agentMandates()}), the Node SDK's
 * {@code agent-request.js}. The rules mirror the gateway and identity validation so that a request the gateway would
 * refuse fails before it leaves the process. Messages name the field, never its value: signature headers, customer
 * and recipient references stay out of them. Amounts stay canonical minor-unit strings; they are never turned into
 * numbers on the wire.
 */
final class AgentRequest {

    private static final Pattern IDEMPOTENCY_KEY = Pattern.compile("^[A-Za-z0-9._:-]{8,128}$");
    private static final Pattern TOOL_NAME = Pattern.compile("^[A-Za-z0-9._:/-]{1,128}$");
    private static final Pattern AGENT_ID = Pattern.compile("^[A-Za-z0-9._:/@-]{1,128}$");
    private static final Pattern METHOD = Pattern.compile("^[A-Za-z]{1,16}$");
    private static final Pattern CURRENCY = Pattern.compile("^[A-Z]{3}$");
    // No leading or trailing whitespace (identity REF pattern); the length is checked separately.
    private static final Pattern REFERENCE = Pattern.compile("^\\S(?:.*\\S)?$", Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern UUID = Pattern.compile(
            "^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$", Pattern.CASE_INSENSITIVE);
    private static final Pattern POSITIVE_MINOR = Pattern.compile("^[1-9][0-9]*$");
    private static final Pattern NON_NEGATIVE_MINOR = Pattern.compile("^(?:0|[1-9][0-9]*)$");
    private static final Pattern ACTION = Pattern.compile(
            "^(?:[a-z][a-z0-9_]{0,31}\\.[a-z][a-z0-9_]{0,63}|custom:[a-z0-9][a-z0-9._-]{0,63})$");
    private static final Pattern ARGUMENTS_DIGEST = Pattern.compile("^sha256:[0-9a-f]{64}$");
    private static final Pattern BODY_DIGEST = Pattern.compile("^(?:sha-256|sha-512)=:[A-Za-z0-9+/]+={0,2}:$");
    private static final Pattern BASE64URL = Pattern.compile("^[A-Za-z0-9_-]+$");
    private static final Pattern VERIFICATION_ID = Pattern.compile("^agv_[0-9a-f]{32}$");
    /** An agent session token: {@code ags_} and base64url of 32 bytes. */
    private static final Pattern SESSION_TOKEN = Pattern.compile("^ags_[A-Za-z0-9_-]{43}$");
    /** An agent signing key id ({@code keyid}): 1-128 printable ASCII characters without spaces. */
    private static final Pattern AGENT_KEY_ID = Pattern.compile("^[\\x21-\\x7e]{1,128}$");
    /** A shared publisher directory entry id. */
    private static final Pattern DIRECTORY_ID = Pattern.compile("^[a-z0-9][a-z0-9._-]{0,63}$");
    // Agent endpoint domain parts (the server's parseAgentEndpointDomain).
    private static final Pattern PORT = Pattern.compile("^[0-9]{1,5}$");
    private static final Pattern DIGITS = Pattern.compile("^[0-9]+$");
    private static final Pattern DOMAIN_LABEL = Pattern.compile("^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$");
    private static final String OCTET = "(?:25[0-5]|2[0-4][0-9]|1[0-9][0-9]|[1-9][0-9]|[0-9])";
    private static final Pattern IPV4 = Pattern.compile("^(?:" + OCTET + "\\.){3}" + OCTET + "$");
    private static final List<String> JWK_KEY_TYPES = List.of("EC", "RSA", "OKP");
    private static final List<String> JWK_CURVES = List.of("P-256", "Ed25519");
    // The status filter of a mandate's reservations: rejected holds are not listed.
    private static final List<String> RESERVATION_FILTER_STATUSES = IdentityAgentValues.RESERVATION_STATUSES
            .subList(0, 4);
    private static final BigInteger SIGNED_64_MAX = BigInteger.valueOf(Long.MAX_VALUE);
    private static final DateTimeFormatter INSTANT = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSS'Z'")
            .withZone(ZoneOffset.UTC);

    static final int MAX_SIGNATURE_HEADER = 8192;
    static final int MAX_AUTHORITY = 255;
    static final int MAX_PATH = 2048;
    static final int MAX_REFERENCE = 256;
    static final int MAX_CURSOR = 512;
    static final int MAX_REASON = 256;
    static final int MAX_RECIPIENTS = 50;
    static final int MAX_COUNT = 1_000_000;
    static final int MAX_PAGE = 100;
    static final int MIN_RESERVE_TTL = 10;
    static final int MAX_RESERVE_TTL = 900;
    static final int MAX_LOOKBACK_DAYS = 3660;
    static final int MAX_ACTIONS = 50;
    static final int MAX_TOOLS = 50;
    static final int MAX_LIST_REFS = 50;
    static final int MAX_VELOCITY = 5;
    static final int MIN_WINDOW_SECONDS = 60;
    static final int MAX_WINDOW_SECONDS = 2_678_400;
    static final int MAX_AUDIENCE = 260;
    static final int MAX_BODY_DIGEST = 160;
    static final int MAX_CREDENTIAL_ID = 1364;
    static final int MAX_CLIENT_DATA_JSON = 4096;
    static final int MAX_AUTHENTICATOR_DATA = 2048;
    static final int MAX_ASSERTION_SIGNATURE = 1024;
    static final int MAX_JWK_MEMBER = 700;
    static final int MAX_JWK_ALG = 16;
    static final int MAX_JWK_KID = 128;
    static final int MAX_RP_ID = 253;
    static final int MIN_SESSION_TTL = 60;
    static final int MAX_SESSION_TTL = 86_400;
    static final int MIN_SESSION_IDLE = 60;
    static final int MAX_SESSION_IDLE = 3_600;
    static final int MAX_RECIPIENT_DISPLAY = 128;
    static final int MAX_RECIPIENT_DISPLAY_DIGITS = 6;

    private AgentRequest() {
    }

    private static ConfigurationException fail(String message) {
        return new ConfigurationException(message);
    }

    /** Text when given ({@code null} and empty are "not given"): length, then format. */
    private static String text(String value, String field, Pattern pattern, int max, boolean required) {
        if (value == null || value.isEmpty()) {
            if (required) {
                throw fail(field + " is required.");
            }
            return null;
        }
        if (max > 0 && value.length() > max) {
            throw fail(field + " is longer than " + max + " characters.");
        }
        if (pattern != null && !pattern.matcher(value).matches()) {
            throw fail(field + " has an invalid format.");
        }
        return value;
    }

    private static String oneOf(String value, String field, List<String> allowed) {
        if (value == null || !allowed.contains(value)) {
            throw fail(field + " must be one of " + String.join(", ", allowed) + ".");
        }
        return value;
    }

    /** A positive canonical minor-unit string within the signed 64-bit range. */
    private static String minor(String value, String field) {
        if (value == null || !POSITIVE_MINOR.matcher(value).matches()
                || new BigInteger(value).compareTo(SIGNED_64_MAX) > 0) {
            throw fail(field + " must be a canonical string in minor units.");
        }
        return value;
    }

    /** A non-negative canonical minor-unit string ({@code "0"} allowed) within the signed 64-bit range. */
    private static String nonNegativeMinor(String value, String field) {
        if (value == null || !NON_NEGATIVE_MINOR.matcher(value).matches()
                || new BigInteger(value).compareTo(SIGNED_64_MAX) > 0) {
            throw fail(field + " must be a non-negative canonical string in minor units.");
        }
        return value;
    }

    private static int range(Integer value, String field, int min, int max) {
        if (value == null || value < min || value > max) {
            throw fail(field + " must be an integer from " + min + " to " + max + ".");
        }
        return value;
    }

    /** A UUID path or filter value (trimmed). */
    static String uuid(String value, String field) {
        String id = value == null ? "" : value.trim();
        if (!UUID.matcher(id).matches()) {
            throw fail(field + " must be a UUID.");
        }
        return id;
    }

    /** A reservation id: the UUID of {@code mandateReservation.reservationId} (trimmed). */
    static String reservationId(String value) {
        return uuid(value, "reservationId");
    }

    /** A mandate id: the UUID the create call returned (trimmed). */
    static String mandateId(String value) {
        return uuid(value, "mandateId");
    }

    /** A session id: the UUID of {@code session.id} (trimmed). */
    static String sessionId(String value) {
        return uuid(value, "sessionId");
    }

    /** An agent session token; the message names the field, never the token. */
    private static String sessionToken(String value, boolean required) {
        return text(value, "sessionToken", SESSION_TOKEN, 0, required);
    }

    /** {@code agentProof}: only an HTTP message signature; {@code null} is an empty object (no proof). */
    private static Map<String, Object> agentProof(IdentityAgentHttpSignature signature) {
        return signature == null
                ? new LinkedHashMap<String, Object>()
                : new LinkedHashMap<String, Object>(Map.of("httpSignature", httpSignature(signature)));
    }

    /** A verification id: {@code verificationId} of a verify answer ({@code agv_} and 32 lowercase hex, trimmed). */
    static String verificationId(String value) {
        String id = value == null ? "" : value.trim();
        if (!VERIFICATION_ID.matcher(id).matches()) {
            throw fail("verificationId has an invalid format.");
        }
        return id;
    }

    private static Map<String, Object> httpSignature(IdentityAgentHttpSignature proof) {
        Map<String, Object> out = new LinkedHashMap<>();
        putIfGiven(out, "signature", text(proof.signature, "agentProof.httpSignature.signature", null,
                MAX_SIGNATURE_HEADER, false));
        putIfGiven(out, "signatureInput", text(proof.signatureInput, "agentProof.httpSignature.signatureInput", null,
                MAX_SIGNATURE_HEADER, false));
        putIfGiven(out, "signatureAgent", text(proof.signatureAgent, "agentProof.httpSignature.signatureAgent", null,
                MAX_SIGNATURE_HEADER, false));
        out.put("method", text(proof.method, "agentProof.httpSignature.method", METHOD, 0, true)
                .toUpperCase(Locale.ROOT));
        out.put("authority", text(proof.authority, "agentProof.httpSignature.authority", null, MAX_AUTHORITY, true));
        String path = text(proof.path, "agentProof.httpSignature.path", null, MAX_PATH, true);
        if (!path.startsWith("/")) {
            throw fail("agentProof.httpSignature.path must start with \"/\".");
        }
        out.put("path", path);
        String query = text(proof.query, "agentProof.httpSignature.query", null, MAX_PATH, false);
        if (query != null) {
            out.put("query", query.startsWith("?") ? query.substring(1) : query);
        }
        putIfGiven(out, "contentDigest", text(proof.contentDigest, "agentProof.httpSignature.contentDigest", null,
                MAX_SIGNATURE_HEADER, false));
        putIfGiven(out, "bodyDigest", text(proof.bodyDigest, "agentProof.httpSignature.bodyDigest", BODY_DIGEST,
                MAX_BODY_DIGEST, false));
        return out;
    }

    /**
     * {@code sha-256=:<base64>:} over the bytes: the {@code Content-Digest} (RFC 9530) of a body, standard base64 with
     * padding.
     */
    static String contentDigest(byte[] body) {
        if (body == null) {
            throw fail("body must be a string or bytes.");
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(body);
            return "sha-256=:" + Base64.getEncoder().encodeToString(digest) + ":";
        } catch (NoSuchAlgorithmException missing) {
            throw new IllegalStateException("SHA-256 is not available.", missing);
        }
    }

    /** {@link #contentDigest(byte[])} of the UTF-8 bytes of the text. */
    static String contentDigest(String body) {
        if (body == null) {
            throw fail("body must be a string or bytes.");
        }
        return contentDigest(body.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * {@code confirmation}: {@code {type: "webauthn", challengeId, credentialId, clientDataJSON, authenticatorData,
     * signature}}; shape and sizes only (Lunixi verifies the assertion).
     */
    static Map<String, Object> confirmation(IdentityAgentConfirmation confirmation, String field) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("type", "webauthn");
        out.put("challengeId", uuid(confirmation.challengeId, field + ".challengeId"));
        out.put("credentialId", text(confirmation.credentialId, field + ".credentialId", BASE64URL,
                MAX_CREDENTIAL_ID, true));
        out.put("clientDataJSON", text(confirmation.clientDataJSON, field + ".clientDataJSON", BASE64URL,
                MAX_CLIENT_DATA_JSON, true));
        out.put("authenticatorData", text(confirmation.authenticatorData, field + ".authenticatorData", BASE64URL,
                MAX_AUTHENTICATOR_DATA, true));
        out.put("signature", text(confirmation.signature, field + ".signature", BASE64URL, MAX_ASSERTION_SIGNATURE,
                true));
        return out;
    }

    /**
     * Body of {@code POST /api/v1/identity/agents/verify}: {@code surface} and {@code idempotencyKey} are required;
     * {@code mandateId} needs {@code amount} unless {@code action} is given; {@code amount} and {@code currency} go
     * together; {@code reserve} and {@code consume} are exclusive and {@code reserveTtlSeconds} needs {@code reserve}.
     */
    static Map<String, Object> verifyBody(IdentityAgentVerifyRequest request) {
        if (request == null) {
            throw fail("agents.verify request must be an object.");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("agentProof", agentProof(request.httpSignature));
        body.put("surface", oneOf(request.surface, "surface", IdentityAgentValues.SURFACES));
        body.put("idempotencyKey", text(request.idempotencyKey, "idempotencyKey", IDEMPOTENCY_KEY, 0, true));
        boolean mandateGiven = request.mandateId != null && !request.mandateId.isEmpty();
        if (mandateGiven) {
            body.put("mandateId", mandateId(request.mandateId));
        }
        boolean amountGiven = request.amount != null && !request.amount.isEmpty();
        String action = text(request.action, "action", ACTION, 0, false);
        if (mandateGiven && !amountGiven && action == null) {
            throw fail("amount is required with mandateId when no action is given.");
        }
        if (amountGiven != (request.currency != null && !request.currency.isEmpty())) {
            throw fail("amount and currency go together.");
        }
        if (amountGiven) {
            body.put("amount", minor(request.amount, "amount"));
            body.put("currency", text(request.currency, "currency", CURRENCY, 0, true));
        }
        putIfGiven(body, "subjectRef", text(request.subjectRef, "subjectRef", REFERENCE, MAX_REFERENCE, false));
        Map<String, Object> context = new LinkedHashMap<>();
        putIfGiven(context, "toolName", text(request.toolName, "context.toolName", TOOL_NAME, 0, false));
        if (request.productContext != null && !request.productContext.isEmpty()) {
            context.put("productContext", oneOf(request.productContext, "context.productContext",
                    IdentityAgentValues.PRODUCT_CONTEXTS));
        }
        putIfGiven(context, "recipientRef", text(request.recipientRef, "context.recipientRef", REFERENCE,
                MAX_REFERENCE, false));
        putIfGiven(context, "accountRef", text(request.accountRef, "context.accountRef", REFERENCE, MAX_REFERENCE,
                false));
        if (request.lookbackDays != null) {
            context.put("lookbackDays", range(request.lookbackDays, "context.lookbackDays", 0, MAX_LOOKBACK_DAYS));
        }
        putIfGiven(context, "instrumentRef", text(request.instrumentRef, "context.instrumentRef", REFERENCE,
                MAX_REFERENCE, false));
        putIfGiven(context, "institutionRef", text(request.institutionRef, "context.institutionRef", REFERENCE,
                MAX_REFERENCE, false));
        if (!context.isEmpty()) {
            body.put("context", context);
        }
        if (Boolean.TRUE.equals(request.reserve) && Boolean.TRUE.equals(request.consume)) {
            throw fail("reserve and consume cannot both be true.");
        }
        if (request.consume != null) {
            body.put("consume", request.consume);
        }
        if (request.reserve != null) {
            body.put("reserve", request.reserve);
        }
        if (request.reserveTtlSeconds != null) {
            if (!Boolean.TRUE.equals(request.reserve)) {
                throw fail("reserveTtlSeconds is only accepted with reserve(true).");
            }
            body.put("reserveTtlSeconds", range(request.reserveTtlSeconds, "reserveTtlSeconds", MIN_RESERVE_TTL,
                    MAX_RESERVE_TTL));
        }
        putIfGiven(body, "action", action);
        putIfGiven(body, "argumentsDigest", text(request.argumentsDigest, "argumentsDigest", ARGUMENTS_DIGEST, 0,
                false));
        putIfGiven(body, "sessionToken", sessionToken(request.sessionToken, false));
        if (request.include != null && !request.include.isEmpty()) {
            List<String> allowed = IdentityAgentValues.VERIFY_INCLUDE_VALUES;
            if (request.include.size() > allowed.size()) {
                throw fail("include must be a list of at most " + allowed.size() + " entries.");
            }
            List<String> include = new ArrayList<>();
            for (int index = 0; index < request.include.size(); index++) {
                String field = "include[" + index + "]";
                String value = oneOf(request.include.get(index), field, allowed);
                if (include.contains(value)) {
                    throw fail(field + " is listed twice.");
                }
                include.add(value);
            }
            body.put("include", include);
        }
        return body;
    }

    /**
     * Body of {@code POST /api/v1/identity/agents/sessions}: {@code surface}, {@code mandateId}, {@code subjectRef}
     * and {@code idempotencyKey} are required.
     */
    static Map<String, Object> sessionOpenBody(IdentityAgentSessionOpenRequest request) {
        if (request == null) {
            throw fail("agents.openSession request must be an object.");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("agentProof", agentProof(request.httpSignature));
        body.put("surface", oneOf(request.surface, "surface", IdentityAgentValues.SURFACES));
        body.put("mandateId", mandateId(request.mandateId));
        body.put("subjectRef", text(request.subjectRef, "subjectRef", REFERENCE, MAX_REFERENCE, true));
        body.put("idempotencyKey", text(request.idempotencyKey, "idempotencyKey", IDEMPOTENCY_KEY, 0, true));
        if (request.ttlSeconds != null) {
            body.put("ttlSeconds", range(request.ttlSeconds, "ttlSeconds", MIN_SESSION_TTL, MAX_SESSION_TTL));
        }
        if (request.idleTimeoutSeconds != null) {
            body.put("idleTimeoutSeconds", range(request.idleTimeoutSeconds, "idleTimeoutSeconds", MIN_SESSION_IDLE,
                    MAX_SESSION_IDLE));
        }
        String toolName = text(request.toolName, "context.toolName", TOOL_NAME, 0, false);
        if (toolName != null) {
            body.put("context", new LinkedHashMap<String, Object>(Map.of("toolName", toolName)));
        }
        return body;
    }

    /**
     * Body of {@code POST /api/v1/identity/agents/sessions/introspect}: {@code {sessionToken, agentProof?}}. The
     * proof is sent only when given (with it the answer carries {@code session.binding}).
     */
    static Map<String, Object> sessionIntrospectBody(String sessionToken, IdentityAgentHttpSignature signature) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sessionToken", sessionToken(sessionToken, true));
        if (signature != null) {
            body.put("agentProof", agentProof(signature));
        }
        return body;
    }

    /**
     * Body of {@code POST /api/v1/identity/agents/sessions/{sessionId}/refresh}:
     * {@code {idempotencyKey, ttlSeconds?}}.
     */
    static Map<String, Object> sessionRefreshBody(String idempotencyKey, Integer ttlSeconds) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("idempotencyKey", text(idempotencyKey, "idempotencyKey", IDEMPOTENCY_KEY, 0, true));
        if (ttlSeconds != null) {
            body.put("ttlSeconds", range(ttlSeconds, "ttlSeconds", MIN_SESSION_TTL, MAX_SESSION_TTL));
        }
        return body;
    }

    /** Body of {@code POST /api/v1/identity/agents/sessions/{sessionId}/end}: {@code {endReason?}}. */
    static Map<String, Object> sessionEndBody(String endReason) {
        Map<String, Object> body = new LinkedHashMap<>();
        if (endReason != null && !endReason.isEmpty()) {
            body.put("endReason", oneOf(endReason, "endReason", IdentityAgentValues.SESSION_REQUESTED_END_REASONS));
        }
        return body;
    }

    /**
     * Body of {@code POST /api/v1/identity/agent-mandates}. {@code perTransactionMax} cannot exceed {@code totalMax}
     * (compared exactly). Without money limits (a no-money mandate) {@code actions} must list catalog codes only
     * ({@link IdentityAgentValues#ACTIONS}, no {@code custom:}), and {@code confirmationAbove} and
     * {@code velocity[].maxAmount} are refused; which catalog actions carry no amount is the server's decision.
     */
    static Map<String, Object> mandateBody(IdentityAgentMandateRequest request) {
        if (request == null) {
            throw fail("agentMandates.create request must be an object.");
        }
        return mandateFields(request, true);
    }

    /**
     * Body of {@code POST /api/v1/identity/agent-mandates/{mandateId}/delegations}: the mandate fields (checked as
     * {@code agentMandates.create} does, the no-money rule included), the delegating agent's HTTP message signature
     * and the idempotency key; no confirmation.
     */
    static Map<String, Object> delegationBody(IdentityAgentMandateDelegationRequest request) {
        if (request == null || request.mandate == null) {
            throw fail("agentMandates.createDelegation request must be an object.");
        }
        if (request.mandate.confirmation != null) {
            throw fail("confirmation is not accepted for a delegated mandate.");
        }
        if (request.httpSignature == null) {
            throw fail("agentProof.httpSignature is required: the delegating agent signs the request.");
        }
        Map<String, Object> body = mandateFields(request.mandate, false);
        body.put("agentProof", agentProof(request.httpSignature));
        body.put("idempotencyKey", text(request.idempotencyKey, "idempotencyKey", IDEMPOTENCY_KEY, 0, true));
        return body;
    }

    /** Without money limits a mandate cannot carry rules that work with amounts. */
    private static final String NO_MONEY_LIMITS = "limits.perTransactionMax, limits.totalMax and limits.currency are "
            + "required unless actions lists only catalog actions that carry no amount (a no-money mandate).";

    /** True for a non-empty {@code actions} list whose every code is in the catalog (no {@code custom:} code). */
    private static boolean onlyCatalogActions(List<IdentityAgentMandateAction> actions) {
        return actions != null && !actions.isEmpty() && actions.stream()
                .allMatch(action -> action != null && IdentityAgentValues.ACTIONS.contains(action.code));
    }

    /** A no-money mandate cannot carry {@code confirmationAbove} or {@code velocity[].maxAmount}. */
    private static void noMoneyRules(IdentityAgentMandateRequest request) {
        if (request.confirmationAbove != null) {
            throw fail("confirmationAbove needs the money limits (limits.perTransactionMax, totalMax, currency).");
        }
        if (request.velocity != null) {
            for (int index = 0; index < request.velocity.size(); index++) {
                IdentityAgentMandateVelocity rule = request.velocity.get(index);
                if (rule != null && rule.maxAmount != null) {
                    throw fail("velocity[" + index + "].maxAmount needs the money limits (limits.perTransactionMax, "
                            + "totalMax, currency).");
                }
            }
        }
    }

    /** {@code limits}: the three money fields together (or none for catalog actions alone), {@code maxCount}. */
    private static Map<String, Object> limits(IdentityAgentMandateRequest request) {
        boolean money = given(request.perTransactionMax) || given(request.totalMax) || given(request.currency);
        Map<String, Object> limits = new LinkedHashMap<>();
        if (!money && !onlyCatalogActions(request.actions)) {
            throw fail(NO_MONEY_LIMITS);
        }
        if (money) {
            String perTransactionMax = minor(request.perTransactionMax, "limits.perTransactionMax");
            String totalMax = minor(request.totalMax, "limits.totalMax");
            if (new BigInteger(perTransactionMax).compareTo(new BigInteger(totalMax)) > 0) {
                throw fail("limits.perTransactionMax cannot exceed limits.totalMax.");
            }
            limits.put("perTransactionMax", perTransactionMax);
            limits.put("totalMax", totalMax);
            limits.put("currency", text(request.currency, "limits.currency", CURRENCY, 0, true));
        }
        if (request.maxCount != null) {
            if (request.maxCount < 1 || request.maxCount > MAX_COUNT) {
                throw fail("limits.maxCount must be an integer from 1 to " + MAX_COUNT + ".");
            }
            limits.put("maxCount", request.maxCount);
        }
        return limits.isEmpty() ? null : limits;
    }

    private static boolean given(String value) {
        return value != null && !value.isEmpty();
    }

    private static Map<String, Object> mandateFields(IdentityAgentMandateRequest request, boolean withConfirmation) {
        Map<String, Object> subject = subject(request.subjectId);

        Map<String, Object> agent = new LinkedHashMap<>();
        agent.put("issuerId", text(request.issuerId, "agent.issuerId", AGENT_ID, 0, true));

        Map<String, Object> limits = limits(request);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("subject", subject);
        body.put("agent", agent);
        putIfGiven(body, "limits", limits);
        if (request.scope) {
            body.put("scope", scope(request.productContexts, request.recipientRefs));
        }
        if (request.validFrom != null) {
            body.put("validFrom", instant(request.validFrom));
        }
        if (request.validUntil == null) {
            throw fail("validUntil is required.");
        }
        body.put("validUntil", instant(request.validUntil));
        if (request.actions != null) {
            body.put("actions", actions(request.actions));
        }
        if (request.tools != null) {
            List<String> tools = new ArrayList<>();
            boundedList(request.tools.size(), "tools", MAX_TOOLS);
            for (int index = 0; index < request.tools.size(); index++) {
                tools.add(text(request.tools.get(index), "tools[" + index + "]", TOOL_NAME, 0, true));
            }
            body.put("tools", tools);
        }
        putIfGiven(body, "audience", text(request.audience, "audience", null, MAX_AUDIENCE, false));
        if (request.velocity != null) {
            body.put("velocity", velocity(request.velocity));
        }
        if (request.confirmationAbove != null) {
            body.put("confirmationAbove", nonNegativeMinor(request.confirmationAbove, "confirmationAbove"));
        }
        if (request.requireBodyBound != null) {
            body.put("integrity", Map.of("requireBodyBound", request.requireBodyBound));
        }
        if (request.delegationAllowed != null) {
            Map<String, Object> delegation = new LinkedHashMap<>();
            delegation.put("allowed", request.delegationAllowed);
            if (request.delegationAllowed) {
                delegation.put("maxDepth", range(request.delegationMaxDepth, "delegation.maxDepth",
                        IdentityAgentValues.DELEGATION_MIN_DEPTH, IdentityAgentValues.DELEGATION_MAX_DEPTH));
            }
            body.put("delegation", delegation);
        }
        if (limits == null || !limits.containsKey("perTransactionMax")) {
            noMoneyRules(request);
        }
        if (withConfirmation && request.confirmation != null) {
            body.put("confirmation", confirmation(request.confirmation, "confirmation"));
        }
        return body;
    }

    /**
     * Body of {@code POST /api/v1/identity/agent-mandates/confirmation-challenges}: the create body the confirmation
     * will be bound to, without {@code confirmation}.
     */
    static Map<String, Object> mandateChallengeBody(IdentityAgentMandateRequest request) {
        Map<String, Object> body = mandateBody(request);
        body.remove("confirmation");
        return body;
    }

    private static void boundedList(int size, String field, int max) {
        if (size < 1 || size > max) {
            throw fail(field + " must be a list of 1 to " + max + " entries.");
        }
    }

    private static List<String> references(List<String> values, String field) {
        boundedList(values.size(), field, MAX_LIST_REFS);
        List<String> out = new ArrayList<>();
        for (int index = 0; index < values.size(); index++) {
            out.add(text(values.get(index), field + "[" + index + "]", REFERENCE, MAX_REFERENCE, true));
        }
        return out;
    }

    /**
     * {@code actions[]}: each code once; amount limits as positive canonical strings ({@code perTransactionMax} at
     * most {@code totalMax}); a data scope or allow-list is not empty. Whether attributes or a limit form fit a
     * catalog action is checked by the server.
     */
    private static List<Map<String, Object>> actions(List<IdentityAgentMandateAction> actions) {
        boundedList(actions.size(), "actions", MAX_ACTIONS);
        List<Map<String, Object>> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int index = 0; index < actions.size(); index++) {
            String field = "actions[" + index + "]";
            IdentityAgentMandateAction action = actions.get(index);
            if (action == null) {
                throw fail(field + " must be an action.");
            }
            String code = text(action.code, field + ".code", ACTION, 0, true);
            if (!seen.add(code)) {
                throw fail(field + ".code is listed twice.");
            }
            Map<String, Object> rule = new LinkedHashMap<>();
            rule.put("code", code);
            Map<String, Object> attributes = attributes(action, field + ".attributes");
            if (!attributes.isEmpty()) {
                rule.put("attributes", attributes);
            }
            Map<String, Object> limits = actionLimits(action, field + ".limits");
            if (!limits.isEmpty()) {
                rule.put("limits", limits);
            }
            if (action.requiresConfirmation != null) {
                rule.put("requiresConfirmation", action.requiresConfirmation);
            }
            if (action.requireBodyBound != null) {
                rule.put("requireBodyBound", action.requireBodyBound);
            }
            out.add(rule);
        }
        return out;
    }

    private static Map<String, Object> attributes(IdentityAgentMandateAction action, String field) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (action.nature != null) {
            out.put("nature", oneOf(action.nature, field + ".nature", IdentityAgentValues.ACTION_NATURES));
        }
        if (action.limitForms != null) {
            List<String> allowed = IdentityAgentValues.ACTION_LIMIT_FORMS;
            boundedList(action.limitForms.size(), field + ".limitForms", allowed.size());
            List<String> forms = new ArrayList<>();
            for (int index = 0; index < action.limitForms.size(); index++) {
                forms.add(oneOf(action.limitForms.get(index), field + ".limitForms[" + index + "]", allowed));
            }
            out.put("limitForms", forms);
        }
        if (action.risk != null) {
            out.put("risk", oneOf(action.risk, field + ".risk", IdentityAgentValues.ACTION_RISKS));
        }
        if (action.reversible != null) {
            out.put("reversible", action.reversible);
        }
        return out;
    }

    private static Map<String, Object> actionLimits(IdentityAgentMandateAction action, String field) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (action.perTransactionMax != null) {
            out.put("perTransactionMax", minor(action.perTransactionMax, field + ".perTransactionMax"));
        }
        if (action.totalMax != null) {
            out.put("totalMax", minor(action.totalMax, field + ".totalMax"));
        }
        if (action.perTransactionMax != null && action.totalMax != null
                && new BigInteger(action.perTransactionMax).compareTo(new BigInteger(action.totalMax)) > 0) {
            throw fail(field + ".perTransactionMax cannot exceed " + field + ".totalMax.");
        }
        if (action.maxCount != null) {
            out.put("maxCount", range(action.maxCount, field + ".maxCount", 1, MAX_COUNT));
        }
        Map<String, Object> dataScope = new LinkedHashMap<>();
        if (action.accountRefs != null) {
            dataScope.put("accountRefs", references(action.accountRefs, field + ".dataScope.accountRefs"));
        }
        if (action.lookbackDays != null) {
            dataScope.put("lookbackDays", range(action.lookbackDays, field + ".dataScope.lookbackDays", 1,
                    MAX_LOOKBACK_DAYS));
        }
        if (!dataScope.isEmpty()) {
            out.put("dataScope", dataScope);
        }
        Map<String, Object> allowList = new LinkedHashMap<>();
        if (action.recipientRefs != null) {
            allowList.put("recipientRefs", references(action.recipientRefs, field + ".allowList.recipientRefs"));
        }
        if (action.instrumentRefs != null) {
            allowList.put("instrumentRefs", references(action.instrumentRefs, field + ".allowList.instrumentRefs"));
        }
        if (action.institutionRefs != null) {
            allowList.put("institutionRefs", references(action.institutionRefs,
                    field + ".allowList.institutionRefs"));
        }
        if (!allowList.isEmpty()) {
            out.put("allowList", allowList);
        }
        return out;
    }

    /** {@code velocity[]}: one rule per window, each with a maximum amount and / or count. */
    private static List<Map<String, Object>> velocity(List<IdentityAgentMandateVelocity> rules) {
        boundedList(rules.size(), "velocity", MAX_VELOCITY);
        List<Map<String, Object>> out = new ArrayList<>();
        Set<Integer> windows = new HashSet<>();
        for (int index = 0; index < rules.size(); index++) {
            String field = "velocity[" + index + "]";
            IdentityAgentMandateVelocity rule = rules.get(index);
            if (rule == null) {
                throw fail(field + " must be a velocity rule.");
            }
            int window = range(rule.windowSeconds, field + ".windowSeconds", MIN_WINDOW_SECONDS, MAX_WINDOW_SECONDS);
            if (!windows.add(window)) {
                throw fail(field + ".windowSeconds is listed twice.");
            }
            if (rule.maxAmount == null && rule.maxCount == null) {
                throw fail(field + " needs maxAmount or maxCount.");
            }
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("windowSeconds", window);
            if (rule.maxAmount != null) {
                entry.put("maxAmount", minor(rule.maxAmount, field + ".maxAmount"));
            }
            if (rule.maxCount != null) {
                entry.put("maxCount", range(rule.maxCount, field + ".maxCount", 1, MAX_COUNT));
            }
            out.add(entry);
        }
        return out;
    }

    /**
     * Body of {@code POST /api/v1/identity/agents/reservations/{reservationId}/commit}: {@code idempotencyKey}
     * required; {@code amount} and {@code argumentsDigest} as the hold was made.
     */
    static Map<String, Object> commitBody(IdentityAgentReservationCommit request) {
        if (request == null) {
            throw fail("agents.commitReservation request must be an object.");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        if (request.amount != null && !request.amount.isEmpty()) {
            body.put("amount", minor(request.amount, "amount"));
        }
        putIfGiven(body, "argumentsDigest", text(request.argumentsDigest, "argumentsDigest", ARGUMENTS_DIGEST, 0,
                false));
        body.put("idempotencyKey", text(request.idempotencyKey, "idempotencyKey", IDEMPOTENCY_KEY, 0, true));
        if (request.confirmation != null) {
            body.put("confirmation", confirmation(request.confirmation, "confirmation"));
        }
        putIfGiven(body, "currency", text(request.currency, "currency", CURRENCY, 0, false));
        putIfGiven(body, "action", text(request.action, "action", ACTION, 0, false));
        putIfGiven(body, "recipientRef", text(request.recipientRef, "recipientRef", REFERENCE, MAX_REFERENCE, false));
        putIfGiven(body, "agentKeyId", text(request.agentKeyId, "agentKeyId", AGENT_KEY_ID, 0, false));
        return body;
    }

    /**
     * Body of {@code POST /api/v1/identity/agents/reservations/{reservationId}/confirmation-challenge}: nothing, or
     * {@code {recipientDisplay}} checked as the Node SDK does: at most 128 UTF-16 code units as given and at least one
     * after trimming; the trimmed text has no control or line-separator characters and at most 6 decimal digits. The
     * value is sent as given (the server trims it); messages never carry it.
     */
    static Map<String, Object> challengeBody(String recipientDisplay) {
        Map<String, Object> body = new LinkedHashMap<>();
        if (recipientDisplay == null) {
            return body;
        }
        String display = trimJs(recipientDisplay);
        if (display.isEmpty() || recipientDisplay.length() > MAX_RECIPIENT_DISPLAY) {
            throw fail("recipientDisplay must be 1 to " + MAX_RECIPIENT_DISPLAY + " characters.");
        }
        int digits = 0;
        for (int index = 0; index < display.length(); ) {
            int point = display.codePointAt(index);
            if (point <= 0x1f || (point >= 0x7f && point <= 0x9f) || point == 0x2028 || point == 0x2029) {
                throw fail("recipientDisplay has an invalid format.");
            }
            if (Character.getType(point) == Character.DECIMAL_DIGIT_NUMBER) {
                digits++;
            }
            index += Character.charCount(point);
        }
        if (digits > MAX_RECIPIENT_DISPLAY_DIGITS) {
            throw fail("recipientDisplay must be masked: at most " + MAX_RECIPIENT_DISPLAY_DIGITS + " digits.");
        }
        body.put("recipientDisplay", recipientDisplay);
        return body;
    }

    /** {@code String.prototype.trim} of JavaScript: WhiteSpace (with U+FEFF) and LineTerminator at both ends. */
    private static String trimJs(String value) {
        int start = 0;
        int end = value.length();
        while (start < end && jsWhitespace(value.charAt(start))) {
            start++;
        }
        while (end > start && jsWhitespace(value.charAt(end - 1))) {
            end--;
        }
        return value.substring(start, end);
    }

    private static boolean jsWhitespace(char c) {
        return c == '\t' || c == '\n' || c == 0x0B || c == '\f' || c == '\r' || c == 0x2028 || c == 0x2029
                || c == 0xFEFF || Character.getType(c) == Character.SPACE_SEPARATOR;
    }

    /**
     * Body of {@code POST /api/v1/identity/agents/reservations/{reservationId}/confirm}:
     * {@code {confirmation, idempotencyKey}}, both required.
     */
    static Map<String, Object> confirmBody(String idempotencyKey, IdentityAgentConfirmation confirmation) {
        if (confirmation == null) {
            throw fail("confirmation is required.");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("confirmation", confirmation(confirmation, "confirmation"));
        body.put("idempotencyKey", text(idempotencyKey, "idempotencyKey", IDEMPOTENCY_KEY, 0, true));
        return body;
    }

    /** Body of {@code POST /api/v1/identity/agents/reservations/{reservationId}/release}: {@code {idempotencyKey}}. */
    static Map<String, Object> releaseBody(String idempotencyKey) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("idempotencyKey", text(idempotencyKey, "idempotencyKey", IDEMPOTENCY_KEY, 0, true));
        return body;
    }

    private static Map<String, Object> scope(List<String> productContexts, List<String> recipientRefs) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (productContexts != null) {
            List<String> allowed = IdentityAgentValues.PRODUCT_CONTEXTS;
            if (productContexts.size() > allowed.size()) {
                throw fail("scope.productContexts must be a list of at most " + allowed.size() + " entries.");
            }
            List<String> contexts = new ArrayList<>();
            for (int index = 0; index < productContexts.size(); index++) {
                contexts.add(oneOf(productContexts.get(index), "scope.productContexts[" + index + "]", allowed));
            }
            out.put("productContexts", contexts);
        }
        if (recipientRefs != null) {
            if (recipientRefs.size() > MAX_RECIPIENTS) {
                throw fail("scope.recipientRefs must be a list of at most " + MAX_RECIPIENTS + " entries.");
            }
            List<String> recipients = new ArrayList<>();
            for (int index = 0; index < recipientRefs.size(); index++) {
                recipients.add(text(recipientRefs.get(index), "scope.recipientRefs[" + index + "]", REFERENCE,
                        MAX_REFERENCE, true));
            }
            out.put("recipientRefs", recipients);
        }
        return out;
    }

    /** Filters of {@code agentMandates.list}: {@code limit} (1-100), {@code cursor}, {@code status}. */
    static Map<String, Object> listQuery(IdentityAgentMandateFilter filter) {
        Map<String, Object> query = new LinkedHashMap<>();
        if (filter == null) {
            return query;
        }
        if (filter.limit != null) {
            if (filter.limit < 1 || filter.limit > MAX_PAGE) {
                throw fail("limit must be an integer from 1 to " + MAX_PAGE + ".");
            }
            query.put("limit", filter.limit);
        }
        putIfGiven(query, "cursor", text(filter.cursor, "cursor", null, MAX_CURSOR, false));
        if (filter.status != null && !filter.status.isEmpty()) {
            query.put("status", oneOf(filter.status, "status", IdentityAgentValues.MANDATE_STATUSES));
        }
        if (filter.parentMandateId != null && !filter.parentMandateId.isEmpty()) {
            query.put("parentMandateId", uuid(filter.parentMandateId, "parentMandateId"));
        }
        return query;
    }

    private static Integer pageLimit(Integer limit) {
        if (limit != null && (limit < 1 || limit > MAX_PAGE)) {
            throw fail("limit must be an integer from 1 to " + MAX_PAGE + ".");
        }
        return limit;
    }

    /** Filters of {@code agentMandates.listReservations}: {@code limit} (1-100), {@code cursor}, {@code status}. */
    static Map<String, Object> reservationListQuery(IdentityAgentReservationFilter filter) {
        Map<String, Object> query = new LinkedHashMap<>();
        if (filter == null) {
            return query;
        }
        putIfGiven(query, "limit", pageLimit(filter.limit));
        putIfGiven(query, "cursor", text(filter.cursor, "cursor", null, MAX_CURSOR, false));
        if (filter.status != null && !filter.status.isEmpty()) {
            query.put("status", oneOf(filter.status, "status", RESERVATION_FILTER_STATUSES));
        }
        return query;
    }

    /** Filters of {@code agentMandates.listSessions}: {@code limit} (1-100), {@code cursor}, {@code status}. */
    static Map<String, Object> sessionListQuery(IdentityAgentSessionFilter filter) {
        Map<String, Object> query = new LinkedHashMap<>();
        if (filter == null) {
            return query;
        }
        putIfGiven(query, "limit", pageLimit(filter.limit));
        putIfGiven(query, "cursor", text(filter.cursor, "cursor", null, MAX_CURSOR, false));
        if (filter.status != null && !filter.status.isEmpty()) {
            query.put("status", oneOf(filter.status, "status", IdentityAgentValues.SESSION_STATUSES));
        }
        return query;
    }

    /**
     * Filters of {@code agents.listVerifications}: {@code limit} (1-100), {@code cursor}, {@code classification},
     * {@code mandateId}, {@code action}, {@code recommendation}, {@code sessionId}, {@code createdFrom},
     * {@code createdTo}.
     */
    static Map<String, Object> verificationListQuery(IdentityAgentVerificationFilter filter) {
        Map<String, Object> query = new LinkedHashMap<>();
        if (filter == null) {
            return query;
        }
        putIfGiven(query, "limit", pageLimit(filter.limit));
        putIfGiven(query, "cursor", text(filter.cursor, "cursor", null, MAX_CURSOR, false));
        if (filter.classification != null && !filter.classification.isEmpty()) {
            query.put("classification", oneOf(filter.classification, "classification",
                    IdentityAgentValues.CLASSIFICATIONS));
        }
        if (filter.mandateId != null && !filter.mandateId.isEmpty()) {
            query.put("mandateId", uuid(filter.mandateId, "mandateId"));
        }
        putIfGiven(query, "action", text(filter.action, "action", ACTION, 0, false));
        if (filter.recommendation != null && !filter.recommendation.isEmpty()) {
            query.put("recommendation", oneOf(filter.recommendation, "recommendation",
                    IdentityAgentValues.RECOMMENDATION_DECISIONS));
        }
        if (filter.sessionId != null && !filter.sessionId.isEmpty()) {
            query.put("sessionId", uuid(filter.sessionId, "sessionId"));
        }
        if (filter.createdFrom != null && filter.createdTo != null && filter.createdFrom.isAfter(filter.createdTo)) {
            throw fail("createdFrom cannot be after createdTo.");
        }
        if (filter.createdFrom != null) {
            query.put("createdFrom", instant(filter.createdFrom));
        }
        if (filter.createdTo != null) {
            query.put("createdTo", instant(filter.createdTo));
        }
        return query;
    }

    private static Map<String, Object> subject(String subjectId) {
        Map<String, Object> subject = new LinkedHashMap<>();
        subject.put("type", "account");
        subject.put("id", text(subjectId, "subject.id", REFERENCE, MAX_REFERENCE, true));
        return subject;
    }

    /**
     * {@code publicKey}: a public JWK with the members of {@code AGENT_CONFIRMATION_KEY_PUBLIC_KEY_FIELDS} only (a
     * private member such as {@code d} is refused), string values, matching the algorithm: ES256 {@code EC}
     * {@code P-256} with {@code x} and {@code y}, RS256 {@code RSA} with {@code n} and {@code e}, EdDSA {@code OKP}
     * {@code Ed25519} with {@code x}.
     */
    private static Map<String, Object> publicKey(Map<String, Object> jwk, String algorithm) {
        if (jwk == null || jwk.isEmpty()) {
            throw fail("publicKey is required.");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> member : jwk.entrySet()) {
            String name = member.getKey();
            if (!IdentityRoutes.AGENT_CONFIRMATION_KEY_PUBLIC_KEY_FIELDS.contains(name)) {
                throw fail("publicKey." + name + " is not accepted; send the public key members only.");
            }
            if (member.getValue() == null) {
                continue;
            }
            if (!(member.getValue() instanceof String value)) {
                throw fail("publicKey." + name + " must be a string.");
            }
            String field = "publicKey." + name;
            switch (name) {
                case "kty" -> out.put(name, oneOf(value, field, JWK_KEY_TYPES));
                case "crv" -> out.put(name, oneOf(value, field, JWK_CURVES));
                case "use" -> out.put(name, oneOf(value, field, List.of("sig")));
                case "alg" -> putIfGiven(out, name, text(value, field, null, MAX_JWK_ALG, false));
                case "kid" -> putIfGiven(out, name, text(value, field, null, MAX_JWK_KID, false));
                default -> putIfGiven(out, name, text(value, field, BASE64URL, MAX_JWK_MEMBER, false));
            }
        }
        if (!out.containsKey("kty")) {
            throw fail("publicKey.kty must be one of " + String.join(", ", JWK_KEY_TYPES) + ".");
        }
        String keyType = switch (algorithm) {
            case "ES256" -> "EC";
            case "RS256" -> "RSA";
            default -> "OKP";
        };
        String curve = switch (algorithm) {
            case "ES256" -> "P-256";
            case "EdDSA" -> "Ed25519";
            default -> null;
        };
        List<String> members = switch (algorithm) {
            case "ES256" -> List.of("x", "y");
            case "RS256" -> List.of("n", "e");
            default -> List.of("x");
        };
        if (!keyType.equals(out.get("kty")) || (curve != null && !curve.equals(out.get("crv")))) {
            throw fail("publicKey does not match algorithm " + algorithm + ".");
        }
        for (String member : members) {
            if (!out.containsKey(member)) {
                throw fail("publicKey." + member + " is required for " + algorithm + ".");
            }
        }
        return out;
    }

    /** Body of {@code POST /api/v1/identity/agent-confirmation-keys}. */
    static Map<String, Object> confirmationKeyBody(IdentityAgentConfirmationKeyRequest request) {
        if (request == null) {
            throw fail("agentConfirmationKeys.register request must be an object.");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("subject", subject(request.subjectId));
        body.put("credentialId", text(request.credentialId, "credentialId", BASE64URL, MAX_CREDENTIAL_ID, true));
        String algorithm = oneOf(request.algorithm, "algorithm", IdentityAgentValues.CONFIRMATION_ALGORITHMS);
        body.put("publicKey", publicKey(request.publicKey, algorithm));
        body.put("algorithm", algorithm);
        body.put("rpId", text(request.rpId, "rpId", null, MAX_RP_ID, true));
        return body;
    }

    /** Body of {@code POST /api/v1/identity/agent-confirmation-keys/query}: the subject and the page filters. */
    static Map<String, Object> confirmationKeyQueryBody(IdentityAgentConfirmationKeyFilter filter) {
        if (filter == null) {
            throw fail("agentConfirmationKeys.list request must be an object.");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("subject", subject(filter.subjectId));
        if (filter.status != null && !filter.status.isEmpty()) {
            body.put("status", oneOf(filter.status, "status", IdentityAgentValues.CONFIRMATION_KEY_STATUSES));
        }
        putIfGiven(body, "limit", pageLimit(filter.limit));
        putIfGiven(body, "cursor", text(filter.cursor, "cursor", null, MAX_CURSOR, false));
        return body;
    }

    /** Body of {@code agentMandates.revoke}: {@code {reason?}}; no reason is sent as {@code {}}. */
    static Map<String, Object> revokeBody(String reason) {
        Map<String, Object> body = new LinkedHashMap<>();
        putIfGiven(body, "reason", text(reason, "reason", null, MAX_REASON, false));
        return body;
    }

    /** Body of {@code agentMandates.revokeAll}: exactly one of {@code subjectRef} and {@code issuerId}. */
    static Map<String, Object> revokeAllBody(IdentityAgentMandateRevokeAllRequest request) {
        if (request == null) {
            throw fail("agentMandates.revokeAll request must be an object.");
        }
        if (given(request.subjectRef) == given(request.issuerId)) {
            throw fail("Exactly one of subjectRef and issuerId is required.");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        putIfGiven(body, "subjectRef", text(request.subjectRef, "subjectRef", REFERENCE, MAX_REFERENCE, false));
        putIfGiven(body, "issuerId", text(request.issuerId, "issuerId", AGENT_ID, 0, false));
        putIfGiven(body, "reason", text(request.reason, "reason", null, MAX_REASON, false));
        return body;
    }

    /**
     * Body of {@code agentMandates.search}: {@code subjectRef} (required, checked like {@code revokeAll}),
     * {@code status?}, {@code issuerId?}, {@code limit?} (1-100), {@code cursor?}. The error never contains the
     * customer id.
     */
    static Map<String, Object> mandateSearchBody(IdentityAgentMandateSearchRequest request) {
        if (request == null) {
            throw fail("agentMandates.search request must be an object.");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("subjectRef", text(request.subjectRef, "subjectRef", REFERENCE, MAX_REFERENCE, true));
        if (request.status != null && !request.status.isEmpty()) {
            body.put("status", oneOf(request.status, "status", IdentityAgentValues.MANDATE_STATUSES));
        }
        putIfGiven(body, "issuerId", text(request.issuerId, "issuerId", AGENT_ID, 0, false));
        if (request.limit != null) {
            if (request.limit < 1 || request.limit > MAX_PAGE) {
                throw fail("limit must be an integer from 1 to " + MAX_PAGE + ".");
            }
            body.put("limit", request.limit);
        }
        putIfGiven(body, "cursor", text(request.cursor, "cursor", null, MAX_CURSOR, false));
        return body;
    }

    /** Body of {@code agents.setEmergencyStop}: {@code {suspended, reason?}}; a reason is required to turn it on. */
    static Map<String, Object> emergencyStopBody(boolean suspended, String reason) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("suspended", suspended);
        String checked = text(reason, "reason", null, MAX_REASON, suspended);
        // A blank reason is dropped when turning the stop off (the server normalises it), refused when turning it on.
        if (checked != null && !trimJs(checked).isEmpty()) {
            body.put("reason", checked);
        } else if (suspended) {
            throw fail("reason is required.");
        }
        return body;
    }

    /** An agent publisher (issuer) id; sent percent-encoded in the path. */
    static String issuerId(String value) {
        return text(value == null ? null : value.trim(), "issuerId", AGENT_ID, 0, true);
    }

    /** Query of {@code agents.getIssuerHistory}: {@code {keyId?}}. */
    static Map<String, Object> issuerHistoryQuery(String keyId) {
        Map<String, Object> query = new LinkedHashMap<>();
        putIfGiven(query, "keyId", text(keyId, "keyId", AGENT_ID, 0, false));
        return query;
    }

    /** A publisher directory entry id (trimmed). */
    static String directoryId(String value) {
        String id = value == null ? "" : value.trim();
        if (!DIRECTORY_ID.matcher(id).matches()) {
            throw fail("directoryId has an invalid format.");
        }
        return id;
    }

    /**
     * Body of {@code agents.addEndpointDomain}: {@code {domain}}, sent as given once it passes the server's rules (see
     * {@link #endpointDomainRejection(String)}).
     */
    static Map<String, Object> endpointDomainBody(String domain) {
        String reason = endpointDomainRejection(domain);
        if (reason != null) {
            throw fail("domain is not a valid agent endpoint domain (" + reason + ").");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("domain", domain);
        return body;
    }

    /**
     * The server's {@code parseAgentEndpointDomain}: the rejection reason
     * ({@link IdentityAgentValues#ENDPOINT_DOMAIN_REJECTIONS}), or {@code null} for a valid domain. A host with an
     * optional port, lower-cased; no scheme, path, wildcard, user info, whitespace or IP address; at least two labels
     * of 1-63 {@code [a-z0-9-]} (no leading or trailing hyphen), at most 253 characters, the last label not all digits.
     */
    static String endpointDomainRejection(String raw) {
        if (raw == null || trimJs(raw).isEmpty()) {
            return "required";
        }
        if (raw.length() > MAX_AUDIENCE) {
            return "too_long";
        }
        String value = trimJs(raw).toLowerCase(Locale.ROOT);
        if (value.contains("://")) {
            return "scheme_not_allowed";
        }
        for (int index = 0; index < value.length(); index++) {
            char c = value.charAt(index);
            if (jsWhitespace(c) || Character.isWhitespace(c)) {
                return "whitespace_not_allowed";
            }
        }
        if (value.contains("*")) {
            return "wildcard_not_allowed";
        }
        if (value.contains("@")) {
            return "userinfo_not_allowed";
        }
        if (value.contains("/") || value.contains("?") || value.contains("#")) {
            return "path_not_allowed";
        }
        if (value.startsWith("[")) {
            return "ip_literal_not_allowed";
        }
        int colon = value.lastIndexOf(':');
        if (colon != -1) {
            String port = value.substring(colon + 1);
            value = value.substring(0, colon);
            if (!PORT.matcher(port).matches() || Integer.parseInt(port) < 1 || Integer.parseInt(port) > 65535
                    || port.startsWith("0")) {
                return "invalid_port";
            }
            if (value.contains(":")) {
                return "ip_literal_not_allowed";
            }
        }
        if (value.endsWith(".")) {
            value = value.substring(0, value.length() - 1);
        }
        if (IPV4.matcher(value).matches()) {
            return "ip_literal_not_allowed";
        }
        String[] labels = value.split("\\.", -1);
        if (value.isEmpty() || value.length() > 253 || labels.length < 2
                || DIGITS.matcher(labels[labels.length - 1]).matches()) {
            return "invalid_hostname";
        }
        for (String label : labels) {
            if (!DOMAIN_LABEL.matcher(label).matches()) {
                return "invalid_hostname";
            }
        }
        return null;
    }

    /**
     * A mandate or reservation that is not found is answered with HTTP 404 (codes
     * {@code identity.agent_mandate.not_found}, {@code identity.agent_mandate.reservation_not_found}), which the
     * transport raises. An envelope with {@code success: false} that still arrives with a 2xx status is raised the same
     * way: a {@link LunixiApiException} with the status from {@code meta.statusCode} (0 when absent) and the code kept,
     * instead of returning an empty value.
     */
    static Map<String, Object> rejectFailure(Map<String, Object> envelope) {
        if (envelope == null || !Boolean.FALSE.equals(envelope.get("success"))) {
            return envelope;
        }
        int status = envelope.get("meta") instanceof Map<?, ?> meta && meta.get("statusCode") instanceof Number number
                ? number.intValue() : 0;
        String code = envelope.get("code") instanceof String text ? text : null;
        String message = envelope.get("message") instanceof String text && !text.isEmpty()
                ? text : "Identity request failed.";
        throw new LunixiApiException(message, status, code, envelope, Envelope.requestId(envelope).orElse(null));
    }

    private static String instant(Instant value) {
        return INSTANT.format(value);
    }

    private static void putIfGiven(Map<String, Object> out, String field, Object value) {
        if (value != null) {
            out.put(field, value);
        }
    }
}
