package com.lunixi.sdk.fraud;

import java.util.List;

/**
 * History import — wire values of {@code /api/v1/fraud/history-imports} ({@link FraudHistoryImportsClient}).
 *
 * <p>A job imports up to 13 months of past events, outcome labels, block / trusted list entries and declared customer
 * profiles, in batches. Imported rows are not billed and raise no alerts; counters are built once the job is sealed.
 * The same lists as the Node SDK's {@code history-import-values.js}.
 */
public final class HistoryImportValues {

    /** What a job imports ({@code kinds}); also the {@code kind} of {@link FraudHistoryImportsClient#upload}. */
    public static final List<String> KINDS = List.of("events", "labels", "list_entries", "customer_profiles");

    /** Job {@code status} values. */
    public static final List<String> STATUSES = List.of(
            "OPEN", "SEALED", "REBUILDING", "DONE", "FAILED", "CANCELLED", "ROLLED_BACK");

    /** {@code label} of an outcome label row. */
    public static final List<String> LABEL_OUTCOMES = List.of("fraud", "legit", "loss_non_fraud");

    /** {@code listType} of a list entry row. */
    public static final List<String> LIST_TYPES = List.of("block", "trusted");

    /** Fields of a create body. */
    public static final List<String> CREATE_FIELDS = List.of("rangeFrom", "cutoverAt", "kinds", "label");

    /** Fields of an outcome label row. */
    public static final List<String> LABEL_FIELDS = List.of("eventId", "paymentId", "label", "labeledAt", "reasonCode");

    /** Fields of a list entry row. */
    public static final List<String> LIST_ENTRY_FIELDS = List.of(
            "ref", "listType", "dataType", "value", "description", "expiresAt");

    /** Fields of a declared customer profile row. */
    public static final List<String> CUSTOMER_PROFILE_FIELDS = List.of(
            "ref", "customerId", "declaredMonthlyIncome", "expectedMonthlyVolume", "declaredAt");

    /**
     * ISO-8601 with an explicit offset ({@code Z} or {@code ±hh:mm}); a timestamp without one is rejected. Matched
     * case-insensitively.
     */
    public static final String TIMESTAMP_PATTERN =
            "^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}(?::\\d{2}(?:\\.\\d{1,9})?)?(?:Z|[+-]\\d{2}:?\\d{2})$";

    /** Events per batch. */
    public static final int MAX_EVENTS_PER_BATCH = 500;
    /** Outcome labels per batch. */
    public static final int MAX_LABELS_PER_BATCH = 1_000;
    /** List entries per batch. */
    public static final int MAX_LIST_ENTRIES_PER_BATCH = 1_000;
    /** Customer profiles per batch. */
    public static final int MAX_CUSTOMER_PROFILES_PER_BATCH = 1_000;
    /** Longest import range, in months before {@code cutoverAt}. */
    public static final int MAX_DEPTH_MONTHS = 13;
    /** Longest job label. */
    public static final int MAX_LABEL_LENGTH = 120;
    /** Largest {@code batchSeq}. */
    public static final int MAX_BATCH_SEQ = 2_147_483_647;
    /** Largest page of {@link FraudHistoryImportsClient#list}. */
    public static final int MAX_LIST_PAGE_SIZE = 100;
    /** Largest page of {@link FraudHistoryImportsClient#listRejections}. */
    public static final int MAX_REJECTIONS_PAGE_SIZE = 500;

    private HistoryImportValues() {
    }
}
