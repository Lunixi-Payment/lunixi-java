package com.lunixi.sdk.sanction;

import java.util.List;

/**
 * Sanction screening webhook event types, delivered in the same signed envelope as every Lunixi webhook. They also
 * fire from the KYC product's AML screening, so reconcile them by the carried customer or session reference.
 */
public final class SanctionEvents {

    /** A screening found a match. */
    public static final String MATCH_DETECTED = "screening.match.detected";
    /** A match was cleared as a false positive. */
    public static final String FALSE_POSITIVE_CLEARED = "screening.false_positive.cleared";
    /** Ongoing monitoring raised an alert. */
    public static final String MONITORING_ALERT_CREATED = "ongoing_monitoring.alert.created";
    /** Ongoing monitoring found nothing new. */
    public static final String MONITORING_CLEAR = "ongoing_monitoring.clear";
    /**
     * A bulk screening job finished ({@code batchId, status, counts, scopeHash, resultsSha256, startedAt,
     * finishedAt, expiresAt}); the event id is {@code <type>:<batchId>}.
     */
    public static final String BATCH_SCREENING_COMPLETED = "sanction.batch_screening.completed";
    /** A bulk screening job failed: the completed payload plus {@code failureCode}. */
    public static final String BATCH_SCREENING_FAILED = "sanction.batch_screening.failed";
    /** A bulk screening job was erased ({@code batchId, erasedAt, certificateSha256}). */
    public static final String BATCH_SCREENING_ERASED = "sanction.batch_screening.erased";
    /**
     * A monitored subject's country was added to the FATF call-for-action list ({@code monitoredEntityId,
     * externalCustomerId, subjectName, fields, country, listCode, listName, listDate, listVersionId,
     * screeningRequestId, detectedAt, caseId, severity}).
     */
    public static final String MONITORING_JURISDICTION_RISK_FOUND = "sanction.monitoring.jurisdiction_risk_found";
    /** Every event type known to this release. */
    public static final List<String> ALL = List.of(MATCH_DETECTED, FALSE_POSITIVE_CLEARED, MONITORING_ALERT_CREATED,
            MONITORING_CLEAR, BATCH_SCREENING_COMPLETED, BATCH_SCREENING_FAILED, BATCH_SCREENING_ERASED,
            MONITORING_JURISDICTION_RISK_FOUND);

    private SanctionEvents() {
    }
}
