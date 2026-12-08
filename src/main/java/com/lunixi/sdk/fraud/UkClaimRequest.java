package com.lunixi.sdk.fraud;

import java.math.BigInteger;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import com.lunixi.sdk.exception.ConfigurationException;

/**
 * Local checks of a UK APP claim body and of its {@code X-Actor-Id}, made before any request (the same rules as the
 * Node SDK's {@code uk-claim-request.js}). Currency is GBP only; amounts are canonical minor-unit strings.
 */
final class UkClaimRequest {

    /** {@code X-Actor-Id}: the analyst recording the claim (1–64 characters, no {@code :}). */
    static final Pattern ACTOR_ID = Pattern.compile("^[A-Za-z0-9._@+-]{1,64}$");
    static final int MAX_PAYMENTS = 200;
    static final int MAX_LINKED_CLAIMS = 20;

    private static final Pattern POSITIVE_MINOR = Pattern.compile("^[1-9][0-9]*$");
    private static final Pattern NONNEGATIVE_MINOR = Pattern.compile("^(0|[1-9][0-9]*)$");

    private UkClaimRequest() {
    }

    /** Validates the {@code X-Actor-Id} value and returns it trimmed. */
    static String actorId(String actorId) {
        return actorId(actorId, "the analyst recording the claim");
    }

    /** Validates the {@code X-Actor-Id} value of {@code who}'s action and returns it trimmed. */
    static String actorId(String actorId, String who) {
        String value = actorId == null ? "" : actorId.trim();
        if (!ACTOR_ID.matcher(value).matches()) {
            throw new ConfigurationException("actorId (X-Actor-Id) is required: " + who + ", "
                    + "1-64 characters of letters, digits and . _ @ + -");
        }
        return value;
    }

    /** Validates a claim against the gateway contract and returns it unchanged. */
    static Map<String, ?> body(Map<String, ?> claim) {
        if (claim == null) {
            throw new ConfigurationException("UK claim must be an object.");
        }
        rejectUnknown(claim, UkClaimValues.CLAIM_FIELDS, "UK claim");
        if (!claim.containsKey("role")) {
            throw new ConfigurationException("role is required (sending | receiving).");
        }
        requireOneOf(claim, "role", UkClaimValues.ROLES, "role");
        requireIso(claim.get("reportedAt"), "reportedAt");
        requireOneOf(claim, "payerType", UkClaimValues.PAYER_TYPES, "payerType");
        requireOneOf(claim, "reportedBy", UkClaimValues.REPORTED_BY, "reportedBy");
        requireOneOf(claim, "scamType", UkClaimValues.SCAM_TYPES, "scamType");
        if (claim.containsKey("currency") && !"GBP".equals(claim.get("currency"))) {
            throw new ConfigurationException("UK reimbursement claims are GBP only.");
        }
        if (claim.containsKey("payerStaffCount") && !isNonNegativeInteger(claim.get("payerStaffCount"))) {
            throw new ConfigurationException("payerStaffCount must be a non-negative integer.");
        }
        requireMinor(claim, "payerTurnoverOrBalanceEurMinor", NONNEGATIVE_MINOR, "payerTurnoverOrBalanceEurMinor");
        requireMinor(claim, "payerAnnualIncomeGbpMinor", NONNEGATIVE_MINOR, "payerAnnualIncomeGbpMinor");
        if (claim.containsKey("linkedClaimIds")) {
            Object linked = claim.get("linkedClaimIds");
            if (!(linked instanceof List) || ((List<?>) linked).size() > MAX_LINKED_CLAIMS) {
                throw new ConfigurationException("linkedClaimIds must be an array of at most 20 ids.");
            }
        }
        Object payments = claim.get("payments");
        if (!(payments instanceof List) || ((List<?>) payments).isEmpty()
                || ((List<?>) payments).size() > MAX_PAYMENTS) {
            throw new ConfigurationException("payments must be an array of 1 to 200 payments.");
        }
        List<?> entries = (List<?>) payments;
        for (int index = 0; index < entries.size(); index++) {
            payment(entries.get(index), "payments[" + index + "]");
        }
        return claim;
    }

    private static void payment(Object entry, String where) {
        if (!(entry instanceof Map)) {
            throw new ConfigurationException(where + " must be an object.");
        }
        Map<?, ?> payment = (Map<?, ?>) entry;
        rejectUnknown(payment, UkClaimValues.PAYMENT_FIELDS, where);
        requireIso(payment.get("executedAt"), where + ".executedAt");
        if (!payment.containsKey("amountMinor")) {
            throw new ConfigurationException(where + ".amountMinor is required.");
        }
        requireMinor(payment, "amountMinor", POSITIVE_MINOR, where + ".amountMinor");
        requireOneOf(payment, "scheme", UkClaimValues.SCHEMES, where + ".scheme");
    }

    private static void rejectUnknown(Map<?, ?> object, List<String> allowed, String where) {
        for (Object key : object.keySet()) {
            if (!allowed.contains(String.valueOf(key))) {
                throw new ConfigurationException("Unknown " + where + " field \"" + key
                        + "\"; the gateway rejects it with 400.");
            }
        }
    }

    private static void requireIso(Object value, String field) {
        if (!(value instanceof String) || !isIsoDate((String) value)) {
            throw new ConfigurationException(field + " must be an ISO 8601 date-time string.");
        }
    }

    private static boolean isIsoDate(String value) {
        try {
            DateTimeFormatter.ISO_DATE_TIME.parse(value);
            return true;
        } catch (DateTimeParseException notDateTime) {
            try {
                LocalDate.parse(value);
                return true;
            } catch (DateTimeParseException notDate) {
                return false;
            }
        }
    }

    private static void requireOneOf(Map<?, ?> object, String key, List<String> values, String field) {
        if (object.containsKey(key) && !values.contains(object.get(key))) {
            throw new ConfigurationException(field + " must be one of: " + String.join(", ", values) + ".");
        }
    }

    private static void requireMinor(Map<?, ?> object, String key, Pattern pattern, String field) {
        if (!object.containsKey(key)) {
            return;
        }
        Object value = object.get(key);
        if (!(value instanceof String) || !pattern.matcher((String) value).matches()) {
            throw new ConfigurationException(field
                    + " must be a minor-unit integer string (e.g. \"250000\"), not a number.");
        }
    }

    private static boolean isNonNegativeInteger(Object value) {
        if (value instanceof Integer || value instanceof Long || value instanceof Short || value instanceof Byte) {
            return ((Number) value).longValue() >= 0;
        }
        return value instanceof BigInteger && ((BigInteger) value).signum() >= 0;
    }
}
