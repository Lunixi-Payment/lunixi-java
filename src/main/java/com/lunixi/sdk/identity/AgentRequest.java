package com.lunixi.sdk.identity;

import java.math.BigInteger;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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

    /** A mandate id: the UUID the create call returned (trimmed). */
    static String mandateId(String value) {
        String id = value == null ? "" : value.trim();
        if (!UUID.matcher(id).matches()) {
            throw fail("mandateId must be a UUID.");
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
        return out;
    }

    /**
     * Body of {@code POST /api/v1/identity/agents/verify}: {@code surface} and {@code idempotencyKey} are required;
     * {@code mandateId} needs {@code amount}; {@code amount} and {@code currency} go together.
     */
    static Map<String, Object> verifyBody(IdentityAgentVerifyRequest request) {
        if (request == null) {
            throw fail("agents.verify request must be an object.");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("agentProof", request.httpSignature == null
                ? new LinkedHashMap<String, Object>()
                : new LinkedHashMap<String, Object>(Map.of("httpSignature", httpSignature(request.httpSignature))));
        body.put("surface", oneOf(request.surface, "surface", IdentityAgentValues.SURFACES));
        body.put("idempotencyKey", text(request.idempotencyKey, "idempotencyKey", IDEMPOTENCY_KEY, 0, true));
        boolean mandateGiven = request.mandateId != null && !request.mandateId.isEmpty();
        if (mandateGiven) {
            body.put("mandateId", mandateId(request.mandateId));
        }
        boolean amountGiven = request.amount != null && !request.amount.isEmpty();
        if (mandateGiven && !amountGiven) {
            throw fail("amount is required with mandateId.");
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
        if (!context.isEmpty()) {
            body.put("context", context);
        }
        if (request.consume != null) {
            body.put("consume", request.consume);
        }
        return body;
    }

    /**
     * Body of {@code POST /api/v1/identity/agent-mandates}. {@code perTransactionMax} cannot exceed {@code totalMax}
     * (compared exactly).
     */
    static Map<String, Object> mandateBody(IdentityAgentMandateRequest request) {
        if (request == null) {
            throw fail("agentMandates.create request must be an object.");
        }
        Map<String, Object> subject = new LinkedHashMap<>();
        subject.put("type", "account");
        subject.put("id", text(request.subjectId, "subject.id", REFERENCE, MAX_REFERENCE, true));

        Map<String, Object> agent = new LinkedHashMap<>();
        agent.put("issuerId", text(request.issuerId, "agent.issuerId", AGENT_ID, 0, true));
        putIfGiven(agent, "actorId", text(request.actorId, "agent.actorId", AGENT_ID, 0, false));

        String perTransactionMax = minor(request.perTransactionMax, "limits.perTransactionMax");
        String totalMax = minor(request.totalMax, "limits.totalMax");
        if (new BigInteger(perTransactionMax).compareTo(new BigInteger(totalMax)) > 0) {
            throw fail("limits.perTransactionMax cannot exceed limits.totalMax.");
        }
        Map<String, Object> limits = new LinkedHashMap<>();
        limits.put("perTransactionMax", perTransactionMax);
        limits.put("totalMax", totalMax);
        limits.put("currency", text(request.currency, "limits.currency", CURRENCY, 0, true));
        if (request.maxCount != null) {
            if (request.maxCount < 1 || request.maxCount > MAX_COUNT) {
                throw fail("limits.maxCount must be an integer from 1 to " + MAX_COUNT + ".");
            }
            limits.put("maxCount", request.maxCount);
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("subject", subject);
        body.put("agent", agent);
        body.put("limits", limits);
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
        return query;
    }

    /** Body of {@code agentMandates.revoke}: {@code {reason?}}; no reason is sent as {@code {}}. */
    static Map<String, Object> revokeBody(String reason) {
        Map<String, Object> body = new LinkedHashMap<>();
        putIfGiven(body, "reason", text(reason, "reason", null, MAX_REASON, false));
        return body;
    }

    /**
     * The agent routes can answer HTTP 200 with {@code success: false} (a mandate that is not found: code
     * {@code identity.agent_mandate.not_found}, {@code meta.statusCode} 404). That is raised as a
     * {@link LunixiApiException} with the status from {@code meta.statusCode} (0 when absent) and the code kept,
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
