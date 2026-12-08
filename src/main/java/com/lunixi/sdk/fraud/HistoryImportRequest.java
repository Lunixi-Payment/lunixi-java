package com.lunixi.sdk.fraud;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import com.lunixi.sdk.exception.ConfigurationException;

/**
 * Local checks of history import requests, made before any request (the same rules as the Node SDK's
 * {@code history-import-request.js}). Rows are checked to be objects with known fields; everything else is checked by
 * the server row by row (a bad row is rejected with a code, not the batch).
 */
final class HistoryImportRequest {

    private static final Pattern UUID = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");
    private static final Pattern TIMESTAMP = Pattern.compile(HistoryImportValues.TIMESTAMP_PATTERN,
            Pattern.CASE_INSENSITIVE);
    private static final Pattern NONNEGATIVE_MINOR = Pattern.compile("^(0|[1-9][0-9]*)$");
    private static final Pattern REJECTIONS_CURSOR = Pattern.compile("^[0-9]{1,19}$");

    /** Per kind: batch endpoint path segment, body key, batch size and the row fields checked before sending. */
    static final class BatchKind {
        final String path;
        final String key;
        final int max;
        private final List<String> fields;

        private BatchKind(String path, String key, int max, List<String> fields) {
            this.path = path;
            this.key = key;
            this.max = max;
            this.fields = fields;
        }
    }

    private static final Map<String, BatchKind> BATCH_KINDS = Map.of(
            "events", new BatchKind("events", "events", HistoryImportValues.MAX_EVENTS_PER_BATCH, null),
            "labels", new BatchKind("labels", "labels", HistoryImportValues.MAX_LABELS_PER_BATCH,
                    HistoryImportValues.LABEL_FIELDS),
            "list_entries", new BatchKind("list-entries", "entries", HistoryImportValues.MAX_LIST_ENTRIES_PER_BATCH,
                    HistoryImportValues.LIST_ENTRY_FIELDS),
            "customer_profiles", new BatchKind("customer-profiles", "profiles",
                    HistoryImportValues.MAX_CUSTOMER_PROFILES_PER_BATCH, HistoryImportValues.CUSTOMER_PROFILE_FIELDS));

    private HistoryImportRequest() {
    }

    /** The batch spec of {@code kind}. */
    static BatchKind kind(String kind) {
        BatchKind spec = kind == null ? null : BATCH_KINDS.get(kind);
        if (spec == null) {
            throw new ConfigurationException("kind must be one of: " + String.join(", ", HistoryImportValues.KINDS) + ".");
        }
        return spec;
    }

    /** Validates a job id (UUID) and returns it URL-encoded for the path. */
    static String jobId(String jobId) {
        if (jobId == null || !UUID.matcher(jobId).matches()) {
            throw new ConfigurationException("jobId must be the history import job's UUID.");
        }
        return URLEncoder.encode(jobId, StandardCharsets.UTF_8);
    }

    /** {@code POST /history-imports} body, returned unchanged. */
    static Map<String, ?> createBody(Map<String, ?> job) {
        if (job == null) {
            throw new ConfigurationException("History import job must be an object.");
        }
        rejectUnknown(job, HistoryImportValues.CREATE_FIELDS, "history import job");
        requireTimestamp(job.get("rangeFrom"), "rangeFrom");
        if (job.containsKey("cutoverAt")) {
            requireTimestamp(job.get("cutoverAt"), "cutoverAt");
        }
        if (job.containsKey("kinds") && !validKinds(job.get("kinds"))) {
            throw new ConfigurationException(
                    "kinds must be a non-empty array of: " + String.join(", ", HistoryImportValues.KINDS) + ".");
        }
        if (job.containsKey("label") && !(job.get("label") instanceof String label
                && label.length() <= HistoryImportValues.MAX_LABEL_LENGTH)) {
            throw new ConfigurationException(
                    "label must be a string of at most " + HistoryImportValues.MAX_LABEL_LENGTH + " characters.");
        }
        return job;
    }

    private static boolean validKinds(Object value) {
        if (!(value instanceof List<?> kinds) || kinds.isEmpty() || kinds.size() > HistoryImportValues.KINDS.size()) {
            return false;
        }
        for (Object kind : kinds) {
            if (!HistoryImportValues.KINDS.contains(kind)) {
                return false;
            }
        }
        return true;
    }

    /** Validates a {@code batchSeq} (1 to {@link HistoryImportValues#MAX_BATCH_SEQ}). */
    static int batchSeq(int batchSeq) {
        if (batchSeq < 1) {
            throw new ConfigurationException(
                    "batchSeq must be an integer from 1 to " + HistoryImportValues.MAX_BATCH_SEQ + ".");
        }
        return batchSeq;
    }

    /** Batch body for one kind: {@code {batchSeq, <events|labels|entries|profiles>}}. */
    static Map<String, Object> batchBody(String kind, int batchSeq, List<? extends Map<String, ?>> rows) {
        BatchKind spec = kind(kind);
        if (rows == null || rows.isEmpty() || rows.size() > spec.max) {
            throw new ConfigurationException("A " + kind + " batch must hold 1-" + spec.max + " rows.");
        }
        for (int index = 0; index < rows.size(); index++) {
            Map<String, ?> row = rows.get(index);
            if (row == null) {
                throw new ConfigurationException("Row " + index + " of the " + kind + " batch must be an object.");
            }
            if (spec.fields != null) {
                rejectUnknown(row, spec.fields, kind + " row " + index);
            }
            if ("customer_profiles".equals(kind)) {
                checkMoney(row, "declaredMonthlyIncome", index);
                checkMoney(row, "expectedMonthlyVolume", index);
            }
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("batchSeq", batchSeq(batchSeq));
        body.put(spec.key, rows);
        return body;
    }

    private static void checkMoney(Map<String, ?> row, String field, int index) {
        if (!row.containsKey(field)) {
            return;
        }
        if (!(row.get(field) instanceof Map<?, ?> money && money.get("amount") instanceof String amount
                && NONNEGATIVE_MINOR.matcher(amount).matches() && money.get("currency") instanceof String currency
                && !currency.isEmpty())) {
            throw new ConfigurationException("Row " + index + ": " + field + " must be {amount, currency} with a "
                    + "minor-unit integer string amount (e.g. \"2500000\"), not a number.");
        }
    }

    /** Validates a page size against {@code max}. */
    static int limit(int limit, int max) {
        if (limit < 1 || limit > max) {
            throw new ConfigurationException("limit must be an integer from 1 to " + max + ".");
        }
        return limit;
    }

    /** Validates a job {@code status} filter. */
    static String status(String status) {
        if (!HistoryImportValues.STATUSES.contains(status)) {
            throw new ConfigurationException(
                    "status must be one of: " + String.join(", ", HistoryImportValues.STATUSES) + ".");
        }
        return status;
    }

    /** Validates the cursor of the rejections list (the previous page's {@code nextCursor}). */
    static String rejectionsCursor(String cursor) {
        if (!REJECTIONS_CURSOR.matcher(cursor).matches()) {
            throw new ConfigurationException("cursor must be the nextCursor string of the previous page.");
        }
        return cursor;
    }

    private static void requireTimestamp(Object value, String field) {
        if (!(value instanceof String text && TIMESTAMP.matcher(text).matches())) {
            throw new ConfigurationException(
                    field + " must be an ISO-8601 timestamp with an explicit offset (Z or ±hh:mm).");
        }
    }

    private static void rejectUnknown(Map<String, ?> object, List<String> allowed, String where) {
        for (String key : object.keySet()) {
            if (!allowed.contains(key)) {
                throw new ConfigurationException(
                        "Unknown " + where + " field \"" + key + "\"; the gateway rejects it with 400.");
            }
        }
    }
}
