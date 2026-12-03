package com.lunixi.sdk.sanction;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.exception.LunixiApiException;
import com.lunixi.sdk.http.Envelope;
import com.lunixi.sdk.http.HttpResult;
import com.lunixi.sdk.http.HttpTransport;
import com.lunixi.sdk.http.Route;
import com.lunixi.sdk.internal.ApiClient;
import com.lunixi.sdk.internal.Checks;
import com.lunixi.sdk.internal.CursorPages;
import com.lunixi.sdk.internal.RequestOptions;
import com.lunixi.sdk.json.Json;

/**
 * Sanction screening ({@code /api/v1/sanction/*}), {@code client.sanction()}.
 *
 * <p>Calls carry the access token minted from your API key (no per-request signature). The key needs the
 * {@code SANCTION_SERVICE} product and the {@code sanction:view_results} permission (403 otherwise).
 *
 * <p>Screening returns matches, not verdicts: the decision is yours. Read a result with
 * {@link #isClearScreening(Map)}: an empty match list is clear only when {@code coverageStatus} is
 * {@code COMPLETE}. When the screening cannot run (no list publication can be pinned) the gateway answers 503 and
 * the call throws {@link com.lunixi.sdk.exception.ServiceUnavailableException}; a {@code 2xx} answer whose
 * {@code status} is not {@code success} throws {@link LunixiApiException}. It never comes back as an empty result.
 *
 * <p>Bodies and filters are checked against {@link SanctionRoutes} before sending: an unknown field or filter, a
 * missing required field, an empty "at least one of" group, a nested list element with unknown or missing fields,
 * or a risk domain / mode outside its set throws {@link ConfigurationException}.
 *
 * <p>Single answers are the envelope's {@code data}. The envelope's {@code requestId} is the HTTP request's id; the
 * screening's own id is {@code screeningRequestId} (name screening). List calls return a {@link SanctionPage}.
 */
public final class SanctionClient {

    private static final Set<String> BLOCKING_DECISIONS = Set.of("block", "blocked", "reject", "rejected", "review",
            "hit", "escalate");

    private static final Pattern ACTOR_ID = Pattern.compile("^[A-Za-z0-9._@+-]{1,64}$");
    private static final Pattern BATCH_KEY = Pattern.compile("^[\\x21-\\x7E]{8,160}$");
    /**
     * The optional Idempotency-Key of a screening (name, wallet, website, account, transaction, public procurement ban); the
     * gateway answers 400 {@code sanction.idempotency_key.invalid} otherwise.
     */
    private static final Pattern SCREENING_KEY = Pattern.compile("^[\\x21-\\x7E]{8,120}$");
    private static final Pattern MINOR = Pattern.compile("^(0|[1-9][0-9]*)$");
    private static final Pattern STORAGE_ERROR_CODE = Pattern.compile("<Code>([A-Za-z0-9.]{1,64})</Code>");
    private static final Map<String, String> BATCH_FILE_TYPES = Map.of(".csv", "text/csv", ".xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ApiClient api;
    private final HttpTransport storage;
    private final Duration storageTimeout;

    /**
     * @param api the gateway client
     */
    public SanctionClient(ApiClient api) {
        this(api, null, Duration.ofSeconds(30));
    }

    /**
     * @param api            the gateway client
     * @param storage        the transport of the bulk screening file part PUTs to the storage host (normally the
     *                       configured transport), or {@code null} when files are not uploaded
     * @param storageTimeout the timeout of each PUT
     */
    public SanctionClient(ApiClient api, HttpTransport storage, Duration storageTimeout) {
        this.api = api;
        this.storage = storage;
        this.storageTimeout = storageTimeout;
    }

    // ── Screening ─────────────────────────────────────────────────────────────────────────────────────────────

    /**
     * Screens a person or organization ({@code POST /screening/name}).
     *
     * @param request {@code name}; optional {@code subjectType} ({@link SanctionValues.SubjectType}),
     *                {@code country}, {@code dateOfBirth}, {@code identifiers} ({@code [{type, value}]}),
     *                {@code riskDomains} ({@link SanctionValues.RiskDomain}), {@code mode}
     *                ({@link SanctionValues.ScreenMode}), {@code threshold}, {@code customerReference},
     *                {@code nationality}, {@code residenceCountry}, {@code registrationCountry}. The last three
     *                (ISO 3166-1 alpha-2; nationality and residence for a person, registration for an organization)
     *                are read only by the country risk lists, never by name matching; the answer's
     *                {@code jurisdictionRisk} reports them. A field that does not apply to the subject type is refused with 400 {@code sanction.screen_name.failed},
     *                details.issues[].code {@code FIELD_NOT_APPLICABLE_FOR_SUBJECT_TYPE}. A country on the FATF call-for-action list turns
     *                an allow into a review ({@code REVIEW_HIGH_RISK_JURISDICTION}); a country never blocks.
     * @return the screening ({@code data})
     */
    public Map<String, Object> screenName(Map<String, ?> request) {
        return screening("screenName", request);
    }

    /**
     * {@link #screenName(Map)} with an {@code Idempotency-Key} header (8–120 printable ASCII characters without spaces;
     * {@code null} sends none).
     */
    public Map<String, Object> screenName(Map<String, ?> request, String idempotencyKey) {
        return unwrapScreening(invokeAs("screenName", Map.of(), null, request, null, idempotencyKey));
    }

    /** Screens a crypto wallet address, an exact match against the listed addresses ({@code POST /screening/wallet}). */
    public Map<String, Object> screenWallet(Map<String, ?> request) {
        return screening("screenWallet", request);
    }

    /**
     * {@link #screenWallet(Map)} with an {@code Idempotency-Key} header (8–120 printable ASCII characters without spaces;
     * {@code null} sends none).
     */
    public Map<String, Object> screenWallet(Map<String, ?> request, String idempotencyKey) {
        return unwrapScreening(invokeAs("screenWallet", Map.of(), null, request, null, idempotencyKey));
    }

    /**
     * Screens a website or host against the websites of the active list publication
     * ({@code POST /screening/website}). The host is compared in canonical form (lower case, punycode, no
     * {@code www.}, port or path): a hit is the listed host itself ({@code EXACT_HOST}) or a subdomain of it
     * ({@code PARENT_DOMAIN}).
     *
     * @param request {@code website} (a URL or host, at most 2048 characters); optional {@code customerReference}
     * @return the screening ({@code data}): {@code screeningRequestId}, {@code website}, {@code domain},
     *         {@code matched}, {@code riskScore}, {@code decision} ({@code review} or {@code allow}, never a block),
     *         {@code hits} and the publication evidence
     */
    public Map<String, Object> screenWebsite(Map<String, ?> request) {
        return screening("screenWebsite", request);
    }

    /**
     * {@link #screenWebsite(Map)} with an {@code Idempotency-Key} header (8–120 printable ASCII characters without spaces;
     * {@code null} sends none).
     */
    public Map<String, Object> screenWebsite(Map<String, ?> request, String idempotencyKey) {
        return unwrapScreening(invokeAs("screenWebsite", Map.of(), null, request, null, idempotencyKey));
    }

    /** Screens a bank account / IBAN against your own deny list and account risk data ({@code POST /screening/account}). */
    public Map<String, Object> screenAccount(Map<String, ?> request) {
        return screening("screenAccount", request);
    }

    /**
     * {@link #screenAccount(Map)} with an {@code Idempotency-Key} header (8–120 printable ASCII characters without spaces;
     * {@code null} sends none).
     */
    public Map<String, Object> screenAccount(Map<String, ?> request, String idempotencyKey) {
        return unwrapScreening(invokeAs("screenAccount", Map.of(), null, request, null, idempotencyKey));
    }

    /** Screens every party and account of a transaction against one list publication ({@code parties} or {@code accounts}). */
    public Map<String, Object> screenTransaction(Map<String, ?> request) {
        return screening("screenTransaction", request);
    }

    /**
     * {@link #screenTransaction(Map)} with an {@code Idempotency-Key} header (8–120 printable ASCII characters without
     * spaces; {@code null} sends none).
     */
    public Map<String, Object> screenTransaction(Map<String, ?> request, String idempotencyKey) {
        return unwrapScreening(invokeAs("screenTransaction", Map.of(), null, request, null, idempotencyKey));
    }

    /**
     * Screens public procurement debarment lists by name and TCKN/VKN (at least one of {@code entityName},
     * {@code tckn}, {@code vkn}). The Turkish procurement list is not published, so {@code coverageStatus} is
     * {@code PARTIAL} and {@code uncoveredSources} names it: no match is not a clean result for it.
     */
    public Map<String, Object> screenPublicProcurementBan(Map<String, ?> request) {
        return screening("screenPublicProcurementBan", request);
    }

    /**
     * {@link #screenPublicProcurementBan(Map)} with an {@code Idempotency-Key} header (8–120 printable ASCII characters without spaces;
     * {@code null} sends none).
     */
    public Map<String, Object> screenPublicProcurementBan(Map<String, ?> request, String idempotencyKey) {
        return unwrapScreening(invokeAs("screenPublicProcurementBan", Map.of(), null, request, null, idempotencyKey));
    }

    /** Screens adverse media. Runs only when your adverse-media policy is enabled. */
    public Map<String, Object> screenAdverseMedia(Map<String, ?> request) {
        return screening("screenAdverseMedia", request);
    }

    /** Evaluates a behavioural risk signal. */
    public Map<String, Object> evaluateBehavioralAlert(Map<String, ?> request) {
        return screening("evaluateBehavioralAlert", request);
    }

    /** @return the first page of earlier screenings */
    public SanctionPage listScreeningHistory() {
        return listScreeningHistory(Map.of());
    }

    /** Earlier screenings (audit trail), newest first ({@code limit}, {@code cursor}). */
    public SanctionPage listScreeningHistory(Map<String, ?> filters) {
        return new SanctionPage(invoke("listScreeningHistory", Map.of(), filters, null));
    }

    /** Every earlier screening, following the cursors. */
    public Iterable<Map<String, Object>> iterateScreeningHistory(Map<String, ?> filters) {
        return CursorPages.iterate(filters, this::listScreeningHistory, SanctionPage::items,
                page -> page.nextCursor().orElse(null));
    }

    // ── Ongoing monitoring ────────────────────────────────────────────────────────────────────────────────────

    /**
     * Registers a subject for ongoing monitoring ({@code POST /monitoring/register}); returns
     * {@code {monitoredEntityId}}. {@code profile} (a map: name, dateOfBirth, country, identifiers…) is sent as the
     * {@code profileJson} string; pass one of the two.
     *
     * @param request {@code externalCustomerId}; optional {@code subjectType}, {@code profile} or
     *                {@code profileJson}, {@code frequency}, {@code riskDomainScope}
     * @return the registration ({@code data})
     */
    public Map<String, Object> registerMonitoring(Map<String, ?> request) {
        Map<String, Object> body = request == null ? new LinkedHashMap<>()
                : Checks.plainMap(request, "registerMonitoring body");
        Object profile = body.remove("profile");
        if (profile != null) {
            if (body.containsKey("profileJson")) {
                throw new ConfigurationException("registerMonitoring takes profile or profileJson, not both.");
            }
            body.put("profileJson", Json.stringify(profile));
        }
        return Envelope.data(invoke("registerMonitoring", Map.of(), null, body));
    }

    /** @return the first page of monitoring alerts */
    public SanctionPage listMonitoringAlerts() {
        return listMonitoringAlerts(Map.of());
    }

    /** New-match alerts raised by monitoring ({@code status}, {@code limit}, {@code cursor}, {@code includeTotal}). */
    public SanctionPage listMonitoringAlerts(Map<String, ?> filters) {
        return new SanctionPage(invoke("listMonitoringAlerts", Map.of(), filters, null));
    }

    /** Every monitoring alert, following the cursors. */
    public Iterable<Map<String, Object>> iterateMonitoringAlerts(Map<String, ?> filters) {
        return CursorPages.iterate(filters, this::listMonitoringAlerts, SanctionPage::items,
                page -> page.nextCursor().orElse(null));
    }

    /** @return the first page of monitored subjects */
    public SanctionPage listMonitoredEntities() {
        return listMonitoredEntities(Map.of());
    }

    /** Monitored subjects; {@code activeOnly} defaults to {@code true} on the gateway. */
    public SanctionPage listMonitoredEntities(Map<String, ?> filters) {
        return new SanctionPage(invoke("listMonitoredEntities", Map.of(), filters, null));
    }

    /** Every monitored subject, following the cursors. */
    public Iterable<Map<String, Object>> iterateMonitoredEntities(Map<String, ?> filters) {
        return CursorPages.iterate(filters, this::listMonitoredEntities, SanctionPage::items,
                page -> page.nextCursor().orElse(null));
    }

    /** @return the first page of monitoring matches */
    public SanctionPage listMonitoringMatches() {
        return listMonitoringMatches(Map.of());
    }

    /** Matches raised by monitoring ({@code status}, {@code limit}, {@code cursor}). */
    public SanctionPage listMonitoringMatches(Map<String, ?> filters) {
        return new SanctionPage(invoke("listMonitoringMatches", Map.of(), filters, null));
    }

    /** Every monitoring match, following the cursors. */
    public Iterable<Map<String, Object>> iterateMonitoringMatches(Map<String, ?> filters) {
        return CursorPages.iterate(filters, this::listMonitoringMatches, SanctionPage::items,
                page -> page.nextCursor().orElse(null));
    }

    /**
     * Freshness of the source lists: {@code {manifest}}. A manifest that could not be produced comes back as
     * {@code status: "failure"} and throws.
     */
    public Map<String, Object> getDatasetFreshness() {
        return unwrapScreening(invoke("getDatasetFreshness", Map.of(), null, null));
    }

    // ── Entity intelligence ───────────────────────────────────────────────────────────────────────────────────

    /** Entity search by name ({@code q}, {@code limit}). */
    public Map<String, Object> searchEntities(Map<String, ?> filters) {
        return Envelope.data(invoke("searchEntities", Map.of(), filters, null));
    }

    /** Entity search by name. */
    public Map<String, Object> searchEntities(String q) {
        return searchEntities(Map.of("q", Checks.text(q, "q")));
    }

    /** @return the entity's risk profile */
    public Map<String, Object> getEntityProfile(String entityId) {
        return getEntityProfile(entityId, null);
    }

    /**
     * The entity's risk profile.
     *
     * @param entityId           the entity id
     * @param screeningRequestId reads the profile on that screening's list publication, or {@code null}
     * @return the profile ({@code data})
     */
    public Map<String, Object> getEntityProfile(String entityId, String screeningRequestId) {
        return Envelope.data(invoke("getEntityProfile", entity(entityId),
                compact("screeningRequestId", screeningRequestId), null));
    }

    /** @return the entity's relationship graph at the gateway's default depth */
    public Map<String, Object> getEntityGraph(String entityId) {
        return getEntityGraph(entityId, null);
    }

    /** The entity's relationship graph; {@code depth} 1–3, or {@code null}. */
    public Map<String, Object> getEntityGraph(String entityId, Integer depth) {
        return Envelope.data(invoke("getEntityGraph", entity(entityId), compact("depth", depth), null));
    }

    /** @return the entity's indirect exposure paths */
    public Map<String, Object> getIndirectExposure(String entityId) {
        return getIndirectExposure(entityId, null, null);
    }

    /**
     * Indirect exposure paths.
     *
     * @param entityId  the entity id
     * @param maxDepth  the longest path, or {@code null}
     * @param entityIds the records of a merged match (sent comma-separated), or {@code null}
     * @return the exposure ({@code data})
     */
    public Map<String, Object> getIndirectExposure(String entityId, Integer maxDepth, List<String> entityIds) {
        return Envelope.data(invoke("getIndirectExposure", entity(entityId),
                compact("maxDepth", maxDepth, "entityIds", idList(entityIds)), null));
    }

    /** @return the entity's ownership aggregation (50% rule) */
    public Map<String, Object> getOwnershipAggregation(String entityId) {
        return getOwnershipAggregation(entityId, null, null);
    }

    /**
     * Ownership aggregation (50% rule).
     *
     * @param entityId  the entity id
     * @param depth     the depth, or {@code null}
     * @param entityIds the records of a merged match (sent comma-separated), or {@code null}
     * @return the aggregation ({@code data})
     */
    public Map<String, Object> getOwnershipAggregation(String entityId, Integer depth, List<String> entityIds) {
        return Envelope.data(invoke("getOwnershipAggregation", entity(entityId),
                compact("depth", depth, "entityIds", idList(entityIds)), null));
    }

    // ── Deny list ─────────────────────────────────────────────────────────────────────────────────────────────

    /** @return the first page of your own deny-list entries */
    public SanctionPage listBlacklistEntries() {
        return listBlacklistEntries(Map.of());
    }

    /** Your own deny-list entries (read only with an API key; {@code limit}, {@code cursor}). */
    public SanctionPage listBlacklistEntries(Map<String, ?> filters) {
        return new SanctionPage(invoke("listBlacklistEntries", Map.of(), filters, null));
    }

    /** Every deny-list entry, following the cursors. */
    public Iterable<Map<String, Object>> iterateBlacklistEntries(Map<String, ?> filters) {
        return CursorPages.iterate(filters, this::listBlacklistEntries, SanctionPage::items,
                page -> page.nextCursor().orElse(null));
    }

    // ── Bulk screening ────────────────────────────────────────────────────────────────────────────────────────
    // Writes need sanction:batch_screen and an actor id, sent as X-Actor-Id (the person in your organization acting;
    // required with an API key). Reads need sanction:batch_view. Heavy writes may answer 503
    // sanction.batch.capacity_busy with Retry-After.

    /** The lists a bulk screening job can cover: {@code {lists}} ({@code riskDomain} narrows). */
    public Map<String, Object> listCatalog(String riskDomain) {
        return Envelope.data(invoke("listCatalog", Map.of(), compact("riskDomain", riskDomain), null));
    }

    /**
     * Opens a job ({@code DRAFT}): {@code name}, optional {@code retentionDays} (1–90, default 30),
     * {@code defaultSubjectType}, {@code listScope}, {@code headlineGroups}. Returns {@code {batch}}.
     *
     * @param idempotencyKey 8–160 printable characters; a retry with the same key returns the same job. When
     *                       {@code null} a random key is sent, so the SDK's own retries cannot open a second job.
     */
    public Map<String, Object> createBatch(Map<String, ?> request, String actorId, String idempotencyKey) {
        String key = idempotencyKey == null ? "sanction-batch-" + UUID.randomUUID() : idempotencyKey;
        return Envelope.data(invokeAs("createBatch", Map.of(), null, request, actorId, key));
    }

    /** {@link #createBatch(Map, String, String)} with a random Idempotency-Key. */
    public Map<String, Object> createBatch(Map<String, ?> request, String actorId) {
        return createBatch(request, actorId, null);
    }

    /** Adds API rows to a {@code DRAFT} job: {@code chunkNo} (0–99) and {@code rows} (at most 5000). */
    public Map<String, Object> appendBatchRows(String batchId, Map<String, ?> request, String actorId) {
        return batchWrite("appendBatchRows", batchId, request, actorId);
    }

    /** File upload, step 1: {@code fileName, contentType, bytes, sha256} → {@code uploadId, parts…}. */
    public Map<String, Object> createBatchUploadSession(String batchId, Map<String, ?> request, String actorId) {
        return batchWrite("createBatchUploadSession", batchId, request, actorId);
    }

    /** File upload, last step: {@code uploadId} and {@code parts [{partNo, etag}]}. */
    public Map<String, Object> completeBatchUpload(String batchId, Map<String, ?> request, String actorId) {
        return batchWrite("completeBatchUpload", batchId, request, actorId);
    }

    /**
     * Uploads a {@code .csv} or {@code .xlsx} file in one call: its sha256, the upload session, a PUT of every part to
     * its signed URL and the completion. The PUTs go straight to the storage host with only the body, never the
     * access token. A failed PUT is not retried and the upload is not completed; call {@code uploadBatchFile} again
     * (a new session replaces the open one).
     *
     * @return what {@link #completeBatchUpload} returns
     */
    public Map<String, Object> uploadBatchFile(String batchId, Path file, String actorId) {
        String actor = actorId(actorId);
        Path fileName = file.getFileName();
        String name = fileName == null ? "" : fileName.toString();
        int dot = name.lastIndexOf('.');
        String type = dot < 0 ? null : BATCH_FILE_TYPES.get(name.substring(dot).toLowerCase(Locale.ROOT));
        if (type == null) {
            throw new ConfigurationException("The batch file must end in .csv or .xlsx.");
        }
        if (storage == null) {
            throw new ConfigurationException("The batch file upload needs a storage transport.");
        }
        long size;
        String sha256;
        try {
            size = Files.size(file);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream in = Files.newInputStream(file)) {
                byte[] buffer = new byte[1 << 16];
                for (int read = in.read(buffer); read >= 0; read = in.read(buffer)) {
                    digest.update(buffer, 0, read);
                }
            }
            sha256 = HexFormat.of().formatHex(digest.digest());
        } catch (IOException | NoSuchAlgorithmException failure) {
            throw new ConfigurationException("The batch file cannot be read.");
        }
        if (size < 1) {
            throw new ConfigurationException("The batch file is empty.");
        }
        Map<String, Object> declaration = new LinkedHashMap<>();
        declaration.put("fileName", name);
        declaration.put("contentType", type);
        declaration.put("bytes", size);
        declaration.put("sha256", sha256);
        Map<String, Object> session = createBatchUploadSession(batchId, declaration, actor);
        List<Map<String, Object>> parts = uploadParts(session, size);
        List<Map<String, Object>> uploaded = new ArrayList<>();
        try (InputStream in = Files.newInputStream(file)) {
            for (Map<String, Object> part : parts) {
                int bytes = ((Number) part.get("bytes")).intValue();
                byte[] body = in.readNBytes(bytes);
                if (body.length != bytes) {
                    throw new ConfigurationException("The batch file became shorter while it was being uploaded.");
                }
                Map<String, Object> done = new LinkedHashMap<>();
                done.put("partNo", part.get("partNo"));
                done.put("etag", putPart((String) part.get("url"), body));
                uploaded.add(done);
            }
        } catch (IOException failure) {
            throw new ConfigurationException("The batch file cannot be read.");
        }
        Map<String, Object> completion = new LinkedHashMap<>();
        completion.put("uploadId", session.get("uploadId"));
        completion.put("parts", uploaded);
        return completeBatchUpload(batchId, completion, actor);
    }

    /** Confirms which file column is which field: {@code mapping} and optional {@code defaultSubjectType}. */
    public Map<String, Object> setBatchColumnMapping(String batchId, Map<String, ?> request, String actorId) {
        return batchWrite("setBatchColumnMapping", batchId, request, actorId);
    }

    /** Validation summary: {@code status, counts, invalidByReason, samples}. */
    public Map<String, Object> getBatchValidation(String batchId) {
        return batchRead("getBatchValidation", batchId);
    }

    /** What the job will cost: {@code estimateRows, estimateAmountMinor, unitFeeMinor, currency, pricingSource}. */
    public Map<String, Object> getBatchEstimate(String batchId) {
        return batchRead("getBatchEstimate", batchId);
    }

    /**
     * Queues the job, confirming the {@code estimateAmountMinor} of {@link #getBatchEstimate} (409
     * {@code sanction.batch.estimate_mismatch} when it changed). Returns {@code {batch}}.
     */
    public Map<String, Object> submitBatch(String batchId, String estimateAmountMinor, String actorId) {
        if (estimateAmountMinor == null || !MINOR.matcher(estimateAmountMinor).matches()) {
            throw new ConfigurationException("estimateAmountMinor must be the estimate's integer string in minor units.");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("confirmEstimate", true);
        body.put("estimateAmountMinor", estimateAmountMinor);
        return batchWrite("submitBatch", batchId, body, actorId);
    }

    /** Cancels the job ({@code reason} may be null); rows screened before stay billed. */
    public Map<String, Object> cancelBatch(String batchId, String actorId, String reason) {
        return batchWrite("cancelBatch", batchId, compact("reason", reason), actorId);
    }

    /** Your jobs, newest first ({@code limit}, {@code cursor}, {@code status}: one or a list). */
    public SanctionPage listBatches(Map<String, ?> filters) {
        return new SanctionPage(invoke("listBatches", Map.of(), filters, null));
    }

    /** Every job, following the cursors. */
    public Iterable<Map<String, Object>> iterateBatches(Map<String, ?> filters) {
        return CursorPages.iterate(filters, this::listBatches, SanctionPage::items,
                page -> page.nextCursor().orElse(null));
    }

    /** One job: {@code {batch}}. */
    public Map<String, Object> getBatch(String batchId) {
        return batchRead("getBatch", batchId);
    }

    /**
     * Result rows without hits: {@code limit, cursor, decision, tier, group, listId, basis, customerReference,
     * status} ({@code decision} and {@code status}: one or a list).
     */
    public SanctionPage listBatchResults(String batchId, Map<String, ?> filters) {
        return new SanctionPage(invoke("listBatchResults", batch(batchId), filters, null));
    }

    /** Every result row, following the cursors. */
    public Iterable<Map<String, Object>> iterateBatchResults(String batchId, Map<String, ?> filters) {
        return CursorPages.iterate(filters, page -> listBatchResults(batchId, page), SanctionPage::items,
                page -> page.nextCursor().orElse(null));
    }

    /** One result row with its hits: {@code {row}}; {@code rowNo} starts at 1. */
    public Map<String, Object> getBatchResultRow(String batchId, int rowNo) {
        if (rowNo < 1) {
            throw new ConfigurationException("rowNo must be a positive integer.");
        }
        Map<String, String> path = batch(batchId);
        path.put("rowNo", Integer.toString(rowNo));
        return Envelope.data(invoke("getBatchResultRow", path, null, null));
    }

    /**
     * A signed report URL (300 s): {@code url, expiresAt, sha256, bytes, fileName}.
     *
     * @param format one of {@link SanctionValues.BatchReportFormat}
     * @param lang   {@code tr}, {@code en} or {@code null}: the language of {@code pdf}
     */
    public Map<String, Object> getBatchReportUrl(String batchId, String format, String lang) {
        if (!SanctionValues.BatchReportFormat.ALL.contains(format)) {
            throw new ConfigurationException("format must be one of "
                    + String.join(", ", SanctionValues.BatchReportFormat.ALL) + ".");
        }
        if (lang != null && !List.of("tr", "en").contains(lang)) {
            throw new ConfigurationException("lang must be tr or en.");
        }
        Map<String, String> path = batch(batchId);
        path.put("format", format);
        return Envelope.data(invoke("getBatchReportUrl", path, compact("lang", lang), null));
    }

    /** Erases the job's rows, results and reports now ({@code reason} may be null): {@code {certificate}}. */
    public Map<String, Object> eraseBatch(String batchId, String actorId, String reason) {
        return batchWrite("eraseBatch", batchId, compact("reason", reason), actorId);
    }

    /** The erasure certificate of an erased job: {@code {certificate}}. */
    public Map<String, Object> getBatchErasureCertificate(String batchId) {
        return batchRead("getBatchErasureCertificate", batchId);
    }

    // ── Reading a result ──────────────────────────────────────────────────────────────────────────────────────

    /**
     * Whether a screening answer can be read as "nothing found".
     *
     * <p>True only when the answer has no match or hit of any kind ({@code matches}, {@code hits},
     * {@code publicationHits}) and, when it reports coverage, its {@code coverageStatus} is {@code COMPLETE}. A
     * {@code PARTIAL} or {@code DEGRADED} screening, a replay without coverage ({@code null}), a wallet held by a
     * listed party ({@code isSanctioned}), a deny-list hit ({@code isBlacklisted}), a matched procurement ban
     * ({@code matched}), a transaction that needs a case ({@code caseRequired}) or a blocking {@code decision} is
     * never clear. Account and adverse-media screening do not report coverage; for them the hits and flags decide.
     *
     * @param result the {@code data} a screening method returned
     * @return {@code true} only for a clean, complete result
     */
    public static boolean isClearScreening(Map<String, ?> result) {
        if (result == null) {
            return false;
        }
        for (String key : List.of("matches", "hits", "publicationHits")) {
            if (result.get(key) instanceof Collection<?> list && !list.isEmpty()) {
                return false;
            }
        }
        for (String key : List.of("isSanctioned", "isBlacklisted", "matched", "caseRequired")) {
            if (Boolean.TRUE.equals(result.get(key))) {
                return false;
            }
        }
        if (result.get("decision") instanceof String decision
                && BLOCKING_DECISIONS.contains(decision.toLowerCase(Locale.ROOT))) {
            return false;
        }
        if (result.containsKey("coverageStatus")) {
            return SanctionValues.CoverageStatus.COMPLETE.equals(result.get("coverageStatus"));
        }
        return true;
    }

    // ── Internals ─────────────────────────────────────────────────────────────────────────────────────────────

    private Map<String, Object> screening(String routeName, Map<String, ?> request) {
        return unwrapScreening(invoke(routeName, Map.of(), null, request));
    }

    /** Sends one route of {@link SanctionRoutes} with the access token (no signature). */
    private Map<String, Object> invoke(String routeName, Map<String, String> path, Map<String, ?> query,
                                       Map<String, ?> body) {
        return invokeAs(routeName, path, query, body, null, null);
    }

    /** {@link #invoke} with the X-Actor-Id and Idempotency-Key of the routes that take them. */
    private Map<String, Object> invokeAs(String routeName, Map<String, String> path, Map<String, ?> query,
                                         Map<String, ?> body, String actorId, String idempotencyKey) {
        Route route = SanctionRoutes.route(routeName);
        RequestOptions.Builder options = RequestOptions.builder();
        if (SanctionRoutes.ACTOR_ROUTES.contains(routeName)) {
            options.actorId(actorId(actorId));
        }
        if (route.idempotencyKey()) {
            if (idempotencyKey == null || !BATCH_KEY.matcher(idempotencyKey).matches()) {
                throw new ConfigurationException("Idempotency-Key must be 8-160 printable ASCII characters without "
                        + "spaces.");
            }
            options.idempotencyKey(idempotencyKey);
        } else if (idempotencyKey != null) {
            if (!SCREENING_KEY.matcher(idempotencyKey).matches()) {
                throw new ConfigurationException("Idempotency-Key of a screening must be 8-120 printable ASCII "
                        + "characters without spaces.");
            }
            options.idempotencyKey(idempotencyKey);
        }
        String filled = route.fill(path);
        if (query != null) {
            pickQuery(routeName, route, query).forEach(options::query);
        }
        Object payload = "GET".equals(route.method()) ? null
                : checkBody(routeName, route, body == null ? Map.of() : body);
        return api.request(route.method(), filled, payload, options.build());
    }

    static Map<String, Object> checkBody(String routeName, Route route, Map<String, ?> body) {
        Map<String, Object> plain = fields(routeName, Checks.plainMap(body, routeName + " body"), route.required(),
                route.optional());
        if (!route.anyOf().isEmpty() && route.anyOf().stream().noneMatch(key -> Checks.presentNonEmpty(plain.get(key)))) {
            throw new ConfigurationException(routeName + " requires at least one of "
                    + String.join(", ", route.anyOf()) + ".");
        }
        for (Map.Entry<String, Object> entry : plain.entrySet()) {
            String label = routeName + "." + entry.getKey();
            SanctionRoutes.NestedFields nested = SanctionRoutes.NESTED_FIELDS.get(label);
            if (nested != null) {
                entry.setValue(checkRows(label, nested, entry.getValue()));
            }
            List<String> allowed = SanctionRoutes.VALUE_SETS.get(label);
            if (allowed != null) {
                checkValues(label, allowed, entry.getValue());
            }
        }
        return plain;
    }

    private static Map<String, Object> fields(String label, Map<String, Object> plain, List<String> required,
                                              List<String> optional) {
        List<String> unknown = new ArrayList<>();
        for (String key : plain.keySet()) {
            if (!required.contains(key) && !optional.contains(key)) {
                unknown.add(key);
            }
        }
        if (!unknown.isEmpty()) {
            throw new ConfigurationException(label + " does not accept " + String.join(", ", unknown) + ".");
        }
        List<String> missing = new ArrayList<>();
        for (String key : required) {
            if (!Checks.presentNonEmpty(plain.get(key))) {
                missing.add(key);
            }
        }
        if (!missing.isEmpty()) {
            throw new ConfigurationException(label + " requires " + String.join(", ", missing) + ".");
        }
        return plain;
    }

    private static List<Map<String, Object>> checkRows(String label, SanctionRoutes.NestedFields spec, Object rows) {
        if (!(rows instanceof Collection<?> list)) {
            throw new ConfigurationException(label + " must be a list.");
        }
        List<Map<String, Object>> out = new ArrayList<>();
        int index = 0;
        for (Object row : list) {
            String rowLabel = label + "[" + index++ + "]";
            out.add(fields(rowLabel, Checks.plainMap(row, rowLabel), spec.required(), spec.optional()));
        }
        return out;
    }

    private static void checkValues(String label, List<String> allowed, Object value) {
        List<String> outside = new ArrayList<>();
        for (Object entry : value instanceof Collection<?> list ? list : List.of(value)) {
            if (!(entry instanceof String text) || !allowed.contains(text)) {
                outside.add(Json.stringify(entry));
            }
        }
        if (!outside.isEmpty()) {
            throw new ConfigurationException(label + " must be one of " + String.join(", ", allowed) + "; got "
                    + String.join(", ", outside) + ".");
        }
    }

    private static Map<String, String> pickQuery(String routeName, Route route, Map<String, ?> filters) {
        List<String> unknown = new ArrayList<>();
        for (Map.Entry<String, ?> entry : filters.entrySet()) {
            if (!route.query().contains(entry.getKey()) && entry.getValue() != null) {
                unknown.add(entry.getKey());
            }
        }
        if (!unknown.isEmpty()) {
            throw new ConfigurationException(routeName + " does not accept the filter(s) "
                    + String.join(", ", unknown) + ".");
        }
        Map<String, String> query = new LinkedHashMap<>();
        for (String key : route.query()) {
            Object value = filters.get(key);
            if (value instanceof Collection<?> list) {
                value = idList(list);
            }
            if (value != null && !"".equals(value)) {
                query.put(key, String.valueOf(value));
            }
        }
        return query;
    }

    /** Member ids of a merged match, sent comma-separated (the gateway accepts both forms). */
    private static String idList(Collection<?> ids) {
        if (ids == null) {
            return null;
        }
        List<String> values = new ArrayList<>();
        for (Object id : ids) {
            String text = id == null ? "" : String.valueOf(id).trim();
            if (!text.isEmpty()) {
                values.add(text);
            }
        }
        return values.isEmpty() ? null : String.join(",", values);
    }

    /**
     * A {@code 2xx} answer that is not {@code status: "success"} is refused rather than read: a screening that did
     * not run must never look like an empty result.
     */
    private static Map<String, Object> unwrapScreening(Map<String, Object> response) {
        if (response.get("status") instanceof String status && !"success".equals(status)) {
            Object message = response.get("message");
            Object statusCode = response.get("statusCode");
            throw new LunixiApiException(message instanceof String text && !text.isEmpty() ? text
                    : "The screening did not complete.",
                    statusCode instanceof Number number ? number.intValue() : 0,
                    Envelope.code(response).orElse(null), response, Envelope.requestId(response).orElse(null));
        }
        return Envelope.data(response);
    }

    private Map<String, Object> batchWrite(String routeName, String batchId, Map<String, ?> body, String actorId) {
        return Envelope.data(invokeAs(routeName, batch(batchId), null, body == null ? Map.of() : body, actorId, null));
    }

    private Map<String, Object> batchRead(String routeName, String batchId) {
        return Envelope.data(invoke(routeName, batch(batchId), null, null));
    }

    private static String actorId(String actorId) {
        String value = actorId == null ? "" : actorId.trim();
        if (!ACTOR_ID.matcher(value).matches()) {
            throw new ConfigurationException("actorId (X-Actor-Id) is required: the person in your organization "
                    + "acting, 1-64 characters of letters, digits and . _ @ + -");
        }
        return value;
    }

    private static Map<String, String> batch(String batchId) {
        Map<String, String> path = new LinkedHashMap<>();
        path.put("batchId", batchId);
        return path;
    }

    /** The session's parts, used only if they are 1..n with http(s) URLs adding up to the file. */
    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> uploadParts(Map<String, Object> session, long size) {
        boolean usable = session.get("uploadId") instanceof String id && !id.isEmpty()
                && session.get("parts") instanceof List<?> list && !list.isEmpty();
        List<Map<String, Object>> parts = new ArrayList<>();
        long total = 0;
        if (usable) {
            int expected = 1;
            for (Object entry : (List<?>) session.get("parts")) {
                if (!(entry instanceof Map<?, ?> part) || !(part.get("partNo") instanceof Number partNo)
                        || partNo.intValue() != expected++ || !(part.get("url") instanceof String url)
                        || !(url.startsWith("https://") || url.startsWith("http://"))
                        || !(part.get("bytes") instanceof Number bytes) || bytes.longValue() < 1
                        || bytes.longValue() > Integer.MAX_VALUE) {
                    usable = false;
                    break;
                }
                total += bytes.longValue();
                parts.add((Map<String, Object>) part);
            }
        }
        if (!usable || total != size) {
            throw new LunixiApiException("The batch upload session did not return usable upload parts.", 0, null,
                    session, null);
        }
        return parts;
    }

    /**
     * The PUT of one part to its signed URL. It deliberately does not use the gateway client: the access token must
     * never reach the storage host. Only the body is sent; returns the part's ETag verbatim.
     */
    private String putPart(String url, byte[] body) {
        HttpResult response;
        try {
            Map<String, String> headers = new LinkedHashMap<>();
            headers.put("Content-Length", Integer.toString(body.length));
            response = storage.sendBytes("PUT", url, headers, body, storageTimeout);
        } catch (LunixiApiException transportFailure) {
            throw new LunixiApiException("Batch file upload to storage failed: " + transportFailure.getMessage(),
                    transportFailure);
        }
        if (!response.isHttpSuccess()) {
            Matcher match = STORAGE_ERROR_CODE.matcher(response.body());
            String code = match.find() ? match.group(1) : null;
            throw new LunixiApiException("Batch file upload to storage failed (HTTP " + response.statusCode()
                    + (code == null ? "" : ", " + code) + ").", response.statusCode(), code, Map.of(), null);
        }
        return response.header("etag").filter(etag -> !etag.isEmpty()).orElseThrow(() -> new LunixiApiException(
                "Storage accepted a part without an ETag.", response.statusCode(), "STORAGE_ETAG_MISSING", Map.of(),
                null));
    }

    private static Map<String, String> entity(String entityId) {
        Map<String, String> path = new LinkedHashMap<>();
        path.put("entityId", entityId);
        return path;
    }

    private static Map<String, Object> compact(Object... pairs) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            if (pairs[i + 1] != null) {
                out.put((String) pairs[i], pairs[i + 1]);
            }
        }
        return out;
    }
}
