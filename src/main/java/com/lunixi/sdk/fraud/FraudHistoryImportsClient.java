package com.lunixi.sdk.fraud;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.http.RoutePage;
import com.lunixi.sdk.internal.ApiClient;
import com.lunixi.sdk.internal.RequestOptions;

/**
 * History import: past events, outcome labels, list entries and declared customer profiles, uploaded in batches to a
 * job.
 *
 * <pre>
 * historyImports().create(job, actorId)                        POST /api/v1/fraud/history-imports
 * historyImports().get(jobId)                                  GET  /api/v1/fraud/history-imports/{id}
 * historyImports().list(limit, cursor, status)                 GET  /api/v1/fraud/history-imports
 * historyImports().listRejections(jobId, limit, cursor)        GET  /api/v1/fraud/history-imports/{id}/rejections
 * historyImports().recordEvents(jobId, batchSeq, rows, actorId)            POST …/{id}/events
 * historyImports().recordLabels(jobId, batchSeq, rows, actorId)            POST …/{id}/labels
 * historyImports().recordListEntries(jobId, batchSeq, rows, actorId)       POST …/{id}/list-entries
 * historyImports().recordCustomerProfiles(jobId, batchSeq, rows, actorId)  POST …/{id}/customer-profiles
 * historyImports().upload(jobId, kind, rows, actorId)          the batch calls above, in order
 * historyImports().seal | cancel | rollback | retryRebuild(jobId, actorId)  POST …/{id}/{action}
 * </pre>
 *
 * <p>Open a job, upload batches, then {@link #seal} it: counters are built from the imported rows in the background.
 * Imported rows are not billed and raise no alerts. Writes need the {@code fraud:override} permission and an
 * {@code actorId} (sent as {@code X-Actor-Id}); reads need {@code fraud:view_decisions}. A batch is identified by kind +
 * {@code batchSeq}: sending the same batch again returns the stored result ({@code replayed: true}). A bad row is
 * rejected with a code ({@code rejections}); the rest of the batch is kept.
 */
public final class FraudHistoryImportsClient {

    private static final String ACTOR = "the person in your organization running the import";

    private final ApiClient api;
    private final String path;

    FraudHistoryImportsClient(ApiClient api, String basePath) {
        this.api = api;
        this.path = basePath + "/history-imports";
    }

    /**
     * Opens a job. {@code rangeFrom} is required and at most 13 months before {@code cutoverAt} (default: now);
     * optional {@code kinds} ({@link HistoryImportValues#KINDS}) and {@code label}. Timestamps need an explicit offset.
     *
     * @param job     the job
     * @param actorId the person in your organization running the import
     * @return the job
     * @throws ConfigurationException when the actor id or the body is invalid; nothing is sent
     */
    public Map<String, Object> create(Map<String, ?> job, String actorId) {
        return create(job, actorId, null);
    }

    /**
     * Opens a job; see {@link #create(Map, String)}.
     *
     * @param job            the job
     * @param actorId        the person in your organization running the import
     * @param idempotencyKey the idempotency key, or {@code null}
     * @return the job
     */
    public Map<String, Object> create(Map<String, ?> job, String actorId, String idempotencyKey) {
        String actor = UkClaimRequest.actorId(actorId, ACTOR);
        Map<String, ?> body = HistoryImportRequest.createBody(job);
        return send(path, body, actor, idempotencyKey);
    }

    /**
     * Job status, per-kind counters, imported time range and field coverage.
     *
     * @param jobId the job's id
     * @return the job
     */
    public Map<String, Object> get(String jobId) {
        String target = path + "/" + HistoryImportRequest.jobId(jobId);
        return dataOf(api.request("GET", target, null, RequestOptions.none()));
    }

    /** @return the first page of your jobs, newest first */
    public RoutePage list() {
        return list(null, null, null);
    }

    /**
     * Your jobs, newest first.
     *
     * @param limit  page size 1–100, or {@code null} for the default
     * @param cursor the previous page's {@code nextCursor}, or {@code null}
     * @param status a {@link HistoryImportValues#STATUSES} value, or {@code null}
     * @return the page
     */
    public RoutePage list(Integer limit, String cursor, String status) {
        RequestOptions.Builder options = RequestOptions.builder();
        if (limit != null) {
            options.query("limit", HistoryImportRequest.limit(limit, HistoryImportValues.MAX_LIST_PAGE_SIZE));
        }
        if (cursor != null && !cursor.isEmpty()) {
            options.query("cursor", cursor);
        }
        if (status != null) {
            options.query("status", HistoryImportRequest.status(status));
        }
        return new RoutePage(api.request("GET", path, null, options.build()));
    }

    /**
     * The first page of a job's rejected rows.
     *
     * @param jobId the job's id
     * @return the page
     */
    public RoutePage listRejections(String jobId) {
        return listRejections(jobId, null, null);
    }

    /**
     * Rejected rows of a job (your {@code eventId} / {@code ref} and a code; values are not stored).
     *
     * @param jobId  the job's id
     * @param limit  page size 1–500, or {@code null} for the default
     * @param cursor the previous page's {@code nextCursor}, or {@code null}
     * @return the page
     */
    public RoutePage listRejections(String jobId, Integer limit, String cursor) {
        String target = path + "/" + HistoryImportRequest.jobId(jobId) + "/rejections";
        RequestOptions.Builder options = RequestOptions.builder();
        if (limit != null) {
            options.query("limit", HistoryImportRequest.limit(limit, HistoryImportValues.MAX_REJECTIONS_PAGE_SIZE));
        }
        if (cursor != null && !cursor.isEmpty()) {
            options.query("cursor", HistoryImportRequest.rejectionsCursor(cursor));
        }
        return new RoutePage(api.request("GET", target, null, options.build()));
    }

    /**
     * Uploads up to 500 past events in the live event format. Events must be before the job's {@code cutoverAt} and
     * not before {@code rangeFrom}.
     *
     * @param jobId    the job's id
     * @param batchSeq 1, 2, 3, … per kind
     * @param events   the events
     * @param actorId  the person in your organization running the import
     * @return the batch result ({@code received}, {@code inserted}, {@code deduplicated}, {@code rejected},
     *         {@code rejections}, {@code replayed})
     */
    public Map<String, Object> recordEvents(String jobId, int batchSeq, List<? extends Map<String, ?>> events,
            String actorId) {
        return recordBatch("events", jobId, batchSeq, events, actorId, null);
    }

    /**
     * Uploads up to 500 past events; see {@link #recordEvents(String, int, List, String)}.
     *
     * @param jobId          the job's id
     * @param batchSeq       1, 2, 3, … per kind
     * @param events         the events
     * @param actorId        the person in your organization running the import
     * @param idempotencyKey the idempotency key, or {@code null}
     * @return the batch result
     */
    public Map<String, Object> recordEvents(String jobId, int batchSeq, List<? extends Map<String, ?>> events,
            String actorId, String idempotencyKey) {
        return recordBatch("events", jobId, batchSeq, events, actorId, idempotencyKey);
    }

    /**
     * Uploads up to 1,000 outcome labels ({@link HistoryImportValues#LABEL_OUTCOMES}), each bound to one of your events
     * by {@code eventId} (or the {@code paymentId} of an imported event). Needs the {@code labels} kind on the job.
     *
     * @param jobId    the job's id
     * @param batchSeq 1, 2, 3, … per kind
     * @param labels   the labels
     * @param actorId  the person in your organization running the import
     * @return the batch result
     */
    public Map<String, Object> recordLabels(String jobId, int batchSeq, List<? extends Map<String, ?>> labels,
            String actorId) {
        return recordBatch("labels", jobId, batchSeq, labels, actorId, null);
    }

    /**
     * Uploads up to 1,000 outcome labels; see {@link #recordLabels(String, int, List, String)}.
     *
     * @param jobId          the job's id
     * @param batchSeq       1, 2, 3, … per kind
     * @param labels         the labels
     * @param actorId        the person in your organization running the import
     * @param idempotencyKey the idempotency key, or {@code null}
     * @return the batch result
     */
    public Map<String, Object> recordLabels(String jobId, int batchSeq, List<? extends Map<String, ?>> labels,
            String actorId, String idempotencyKey) {
        return recordBatch("labels", jobId, batchSeq, labels, actorId, idempotencyKey);
    }

    /**
     * Uploads up to 1,000 block / trusted list entries. They take effect on live decisions as soon as they are
     * written. Needs the {@code list_entries} kind.
     *
     * @param jobId    the job's id
     * @param batchSeq 1, 2, 3, … per kind
     * @param entries  the list entries
     * @param actorId  the person in your organization running the import
     * @return the batch result
     */
    public Map<String, Object> recordListEntries(String jobId, int batchSeq, List<? extends Map<String, ?>> entries,
            String actorId) {
        return recordBatch("list_entries", jobId, batchSeq, entries, actorId, null);
    }

    /**
     * Uploads up to 1,000 list entries; see {@link #recordListEntries(String, int, List, String)}.
     *
     * @param jobId          the job's id
     * @param batchSeq       1, 2, 3, … per kind
     * @param entries        the list entries
     * @param actorId        the person in your organization running the import
     * @param idempotencyKey the idempotency key, or {@code null}
     * @return the batch result
     */
    public Map<String, Object> recordListEntries(String jobId, int batchSeq, List<? extends Map<String, ?>> entries,
            String actorId, String idempotencyKey) {
        return recordBatch("list_entries", jobId, batchSeq, entries, actorId, idempotencyKey);
    }

    /**
     * Uploads up to 1,000 declared customer profiles (monthly income and/or expected monthly volume as
     * {@code {amount, currency}} with a minor-unit string amount). For each customer the latest {@code declaredAt}
     * wins. Needs the {@code customer_profiles} kind.
     *
     * @param jobId    the job's id
     * @param batchSeq 1, 2, 3, … per kind
     * @param profiles the customer profiles
     * @param actorId  the person in your organization running the import
     * @return the batch result
     */
    public Map<String, Object> recordCustomerProfiles(String jobId, int batchSeq,
            List<? extends Map<String, ?>> profiles, String actorId) {
        return recordBatch("customer_profiles", jobId, batchSeq, profiles, actorId, null);
    }

    /**
     * Uploads up to 1,000 customer profiles; see {@link #recordCustomerProfiles(String, int, List, String)}.
     *
     * @param jobId          the job's id
     * @param batchSeq       1, 2, 3, … per kind
     * @param profiles       the customer profiles
     * @param actorId        the person in your organization running the import
     * @param idempotencyKey the idempotency key, or {@code null}
     * @return the batch result
     */
    public Map<String, Object> recordCustomerProfiles(String jobId, int batchSeq,
            List<? extends Map<String, ?>> profiles, String actorId, String idempotencyKey) {
        return recordBatch("customer_profiles", jobId, batchSeq, profiles, actorId, idempotencyKey);
    }

    /**
     * Uploads {@code rows} of one kind in batches numbered from 1; see {@link #upload(String, String, List, String, int)}.
     *
     * @param jobId   the job's id
     * @param kind    a {@link HistoryImportValues#KINDS} value
     * @param rows    the rows
     * @param actorId the person in your organization running the import
     * @return the upload summary
     */
    public Map<String, Object> upload(String jobId, String kind, List<? extends Map<String, ?>> rows, String actorId) {
        return upload(jobId, kind, rows, actorId, 1);
    }

    /**
     * Splits {@code rows} of one kind into batches of the largest allowed size and uploads them one after another,
     * numbering them from {@code startBatchSeq}. To resume after an error, call again with the remaining rows and the
     * next {@code batchSeq}; an already uploaded batch with the same content is returned as stored, not written twice.
     *
     * @param jobId         the job's id
     * @param kind          a {@link HistoryImportValues#KINDS} value
     * @param rows          the rows
     * @param actorId       the person in your organization running the import
     * @param startBatchSeq the {@code batchSeq} of the first batch
     * @return {@code batches}, {@code lastBatchSeq}, {@code received}, {@code inserted}, {@code deduplicated},
     *         {@code rejected} and {@code rejections} (every rejected row with its {@code batchSeq})
     */
    public Map<String, Object> upload(String jobId, String kind, List<? extends Map<String, ?>> rows, String actorId,
            int startBatchSeq) {
        HistoryImportRequest.BatchKind spec = HistoryImportRequest.kind(kind);
        if (rows == null || rows.isEmpty()) {
            throw new ConfigurationException("rows must be a non-empty array.");
        }
        String actor = UkClaimRequest.actorId(actorId, ACTOR);
        HistoryImportRequest.jobId(jobId);
        int batchSeq = HistoryImportRequest.batchSeq(startBatchSeq);
        if ((long) batchSeq + (rows.size() - 1) / spec.max > HistoryImportValues.MAX_BATCH_SEQ) {
            throw new ConfigurationException(
                    "batchSeq must be an integer from 1 to " + HistoryImportValues.MAX_BATCH_SEQ + ".");
        }
        long[] totals = new long[4];
        Integer lastBatchSeq = null;
        int batches = 0;
        List<Map<String, Object>> rejections = new ArrayList<>();
        for (int offset = 0; offset < rows.size(); offset += spec.max) {
            List<? extends Map<String, ?>> chunk = rows.subList(offset, Math.min(rows.size(), offset + spec.max));
            Map<String, Object> result = recordBatch(kind, jobId, batchSeq, chunk, actor, null);
            batches++;
            lastBatchSeq = batchSeq;
            String[] keys = {"received", "inserted", "deduplicated", "rejected"};
            for (int i = 0; i < keys.length; i++) {
                if (result.get(keys[i]) instanceof Number number) {
                    totals[i] += number.longValue();
                }
            }
            if (result.get("rejections") instanceof List<?> list) {
                for (Object rejection : list) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    if (rejection instanceof Map<?, ?> map) {
                        map.forEach((key, value) -> row.put(String.valueOf(key), value));
                    }
                    row.put("batchSeq", batchSeq);
                    rejections.add(row);
                }
            }
            batchSeq++;
        }
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("batches", batches);
        summary.put("lastBatchSeq", lastBatchSeq);
        summary.put("received", totals[0]);
        summary.put("inserted", totals[1]);
        summary.put("deduplicated", totals[2]);
        summary.put("rejected", totals[3]);
        summary.put("rejections", rejections);
        return summary;
    }

    /**
     * Marks the upload as finished; counters are built in the background.
     *
     * @param jobId   the job's id
     * @param actorId the person in your organization running the import
     * @return the job
     */
    public Map<String, Object> seal(String jobId, String actorId) {
        return jobAction(jobId, "seal", actorId);
    }

    /**
     * Stops an open job. Imported rows are kept; use {@link #rollback} to remove them.
     *
     * @param jobId   the job's id
     * @param actorId the person in your organization running the import
     * @return the job
     */
    public Map<String, Object> cancel(String jobId, String actorId) {
        return jobAction(jobId, "cancel", actorId);
    }

    /**
     * Removes the rows written by this job (live data is never touched). Allowed before counters are built. Large jobs
     * are removed in parts: call again while the result's {@code completed} is false.
     *
     * @param jobId   the job's id
     * @param actorId the person in your organization running the import
     * @return the rollback result
     */
    public Map<String, Object> rollback(String jobId, String actorId) {
        return jobAction(jobId, "rollback", actorId);
    }

    /**
     * Queues a failed job again; building continues from the last completed step.
     *
     * @param jobId   the job's id
     * @param actorId the person in your organization running the import
     * @return the job
     */
    public Map<String, Object> retryRebuild(String jobId, String actorId) {
        return jobAction(jobId, "retry-rebuild", actorId);
    }

    private Map<String, Object> recordBatch(String kind, String jobId, int batchSeq,
            List<? extends Map<String, ?>> rows, String actorId, String idempotencyKey) {
        String id = HistoryImportRequest.jobId(jobId);
        String actor = UkClaimRequest.actorId(actorId, ACTOR);
        Map<String, Object> body = HistoryImportRequest.batchBody(kind, batchSeq, rows);
        return send(path + "/" + id + "/" + HistoryImportRequest.kind(kind).path, body, actor, idempotencyKey);
    }

    private Map<String, Object> jobAction(String jobId, String action, String actorId) {
        String id = HistoryImportRequest.jobId(jobId);
        String actor = UkClaimRequest.actorId(actorId, ACTOR);
        return send(path + "/" + id + "/" + action, null, actor, null);
    }

    private Map<String, Object> send(String target, Object body, String actor, String idempotencyKey) {
        RequestOptions options = RequestOptions.builder().actorId(actor).idempotencyKey(idempotencyKey).build();
        return dataOf(api.request("POST", target, body, options));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> dataOf(Map<String, Object> response) {
        if (response == null) {
            return Map.of();
        }
        return response.get("data") instanceof Map<?, ?> data ? (Map<String, Object>) data : response;
    }
}
