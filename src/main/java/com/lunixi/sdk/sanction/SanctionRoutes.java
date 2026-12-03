package com.lunixi.sdk.sanction;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.lunixi.sdk.http.Route;

/**
 * The single description of every sanction route an API key can reach ({@code /api/v1/sanction/*}): method, path
 * template, the body fields the gateway forwards to the sanction service, the query parameters it reads, the nested
 * list fields and the value sets. {@link SanctionClient} checks a call against it before sending (fields outside the
 * service's request are otherwise dropped silently). The tables are the Node SDK's {@code SANCTION_ROUTES},
 * {@code SANCTION_NESTED_FIELDS} and {@code SANCTION_VALUE_SETS}, and the shared catalog's groups of the same names.
 *
 * <p>Every route needs {@code sanction:view_results}. Not listed, on purpose: the screening report PDF (panel
 * session only), the deny-list write and the analyst decision, approval and assignment routes (permissions an API key
 * does not carry), and the list-source syncs (compliance operator routes).
 */
public final class SanctionRoutes {

    /**
     * The fields of a nested list, checked element by element.
     *
     * @param required fields each element needs
     * @param optional other fields an element may carry
     */
    public record NestedFields(List<String> required, List<String> optional) {
        public NestedFields {
            required = List.copyOf(required);
            optional = List.copyOf(optional);
        }
    }

    /** Nested list rules by {@code route.field}. */
    public static final Map<String, NestedFields> NESTED_FIELDS = Map.of(
            "screenName.identifiers", new NestedFields(List.of("type", "value"), List.of()),
            "screenTransaction.parties", new NestedFields(List.of("name"),
                    List.of("role", "subjectType", "countryCode", "customerId", "dateOfBirth", "nationalId")),
            "screenTransaction.accounts", new NestedFields(List.of("accountType", "value"),
                    List.of("role", "providerCode", "chain")),
            "createBatch.headlineGroups", new NestedFields(List.of("id", "listIds"), List.of("labelTr", "labelEn")),
            "completeBatchUpload.parts", new NestedFields(List.of("partNo", "etag"), List.of()),
            "appendBatchRows.rows", new NestedFields(List.of("name"),
                    List.of("subjectType", "dateOfBirth", "country", "identifiers", "customerReference",
                            "nationality", "residenceCountry", "registrationCountry")));

    /** Value sets by {@code route.field}, checked before sending; the sanction service refuses anything else. */
    public static final Map<String, List<String>> VALUE_SETS = Map.of(
            "screenName.riskDomains", SanctionValues.RiskDomain.ALL,
            "screenName.mode", SanctionValues.ScreenMode.ALL,
            "screenName.subjectType", SanctionValues.SubjectType.ALL,
            "screenWallet.mode", SanctionValues.WalletScreenMode.ALL,
            "registerMonitoring.subjectType", SanctionValues.SubjectType.ALL,
            "registerMonitoring.riskDomainScope", SanctionValues.RiskDomain.ALL,
            "createBatch.defaultSubjectType", SanctionValues.SubjectType.ALL,
            // A row's subject type; the gateway checks it (listed for the catalog).
            "appendBatchRows.rows.subjectType", SanctionValues.SubjectType.ALL,
            "setBatchColumnMapping.defaultSubjectType", SanctionValues.SubjectType.ALL);

    /**
     * The bulk screening writes: they carry {@code X-Actor-Id} (the Node table's {@code actorId: true}), the person
     * in the organization acting; required with an API key.
     */
    public static final java.util.Set<String> ACTOR_ROUTES = java.util.Set.of("createBatch",
            "createBatchUploadSession", "completeBatchUpload", "appendBatchRows", "setBatchColumnMapping",
            "submitBatch", "cancelBatch", "eraseBatch");

    /** Every route by name, in the Node table's order. */
    public static final Map<String, Route> ROUTES;

    private static final String BASE = "/api/v1/sanction";
    private static final List<String> PAGE_QUERY = List.of("limit", "cursor");

    static {
        Map<String, Route> routes = new LinkedHashMap<>();
        routes.put("screenName", screening("/screening/name").withRequired("name")
                .withOptional("subjectType", "country", "dateOfBirth", "identifiers", "riskDomains", "mode",
                        "threshold", "customerReference", "nationality", "residenceCountry", "registrationCountry"));
        routes.put("screenWallet", screening("/screening/wallet").withRequired("walletAddress")
                .withOptional("chain", "mode", "customerReference"));
        routes.put("screenWebsite", screening("/screening/website").withRequired("website")
                .withOptional("customerReference"));
        routes.put("screenAccount", screening("/screening/account").withRequired("accountValue", "accountScheme")
                .withOptional("providerCode", "productChannel", "customerReference"));
        // Neither parties nor accounts: the sanction service holds the transaction as not screenable.
        routes.put("screenTransaction", screening("/screening/transaction")
                .withOptional("transactionType", "direction", "amount", "currency", "channel", "occurredAt",
                        "parties", "accounts", "metadataJson")
                .withAnyOf("parties", "accounts"));
        routes.put("screenPublicProcurementBan", screening("/intelligence/public-procurement-ban")
                .withOptional("entityName", "tckn", "vkn", "entityType", "onlyActive", "limit", "customerReference",
                        "productChannel")
                .withAnyOf("entityName", "tckn", "vkn"));
        routes.put("screenAdverseMedia", screening("/intelligence/adverse-media")
                .withOptional("entityName", "entityType", "tckn", "vkn", "countryCode", "limit", "onlyActive",
                        "customerReference", "productChannel"));
        routes.put("evaluateBehavioralAlert", screening("/intelligence/behavioral-alert")
                .withOptional("subjectReference", "customerReference", "productChannel", "velocityScore",
                        "unusualPattern", "countryRiskLevel", "metadataJson"));
        routes.put("listScreeningHistory", get("/screening/history").withQuery(PAGE_QUERY));

        routes.put("registerMonitoring", Route.of("POST", BASE + "/monitoring/register")
                .withRequired("externalCustomerId")
                .withOptional("subjectType", "profileJson", "frequency", "riskDomainScope"));
        routes.put("listMonitoringAlerts", get("/monitoring/alerts")
                .withQuery(List.of("status", "limit", "cursor", "includeTotal")));
        routes.put("listMonitoredEntities", get("/monitoring/entities")
                .withQuery(List.of("activeOnly", "limit", "cursor", "includeTotal")));
        routes.put("listMonitoringMatches", get("/monitoring/matches").withQuery(List.of("status", "limit",
                "cursor")));
        routes.put("getDatasetFreshness", get("/monitoring/dataset-freshness"));

        routes.put("searchEntities", get("/intelligence/entity-search").withQuery("q", "limit"));
        routes.put("getEntityProfile", get("/intelligence/entity-profiles/:entityId")
                .withQuery("screeningRequestId"));
        routes.put("getEntityGraph", get("/intelligence/entity-graph/:entityId").withQuery("depth"));
        routes.put("getIndirectExposure", get("/intelligence/indirect-exposure/:entityId")
                .withQuery("maxDepth", "entityIds"));
        routes.put("getOwnershipAggregation", get("/intelligence/ownership-aggregation/:entityId")
                .withQuery("depth", "entityIds"));

        routes.put("listBlacklistEntries", get("/blacklist").withQuery(PAGE_QUERY));

        // Bulk screening: writes need sanction:batch_screen and X-Actor-Id (ACTOR_ROUTES), reads
        // sanction:batch_view.
        routes.put("listCatalog", get("/lists").withQuery("riskDomain"));
        routes.put("createBatch", post("/batches").keyed().withRequired("name")
                .withOptional("retentionDays", "defaultSubjectType", "listScope", "headlineGroups"));
        routes.put("createBatchUploadSession", post("/batches/:batchId/upload-session")
                .withRequired("fileName", "contentType", "bytes", "sha256"));
        routes.put("completeBatchUpload", post("/batches/:batchId/upload-complete").withRequired("uploadId", "parts"));
        routes.put("appendBatchRows", post("/batches/:batchId/rows").withRequired("chunkNo", "rows"));
        routes.put("setBatchColumnMapping", post("/batches/:batchId/column-mapping").withRequired("mapping")
                .withOptional("defaultSubjectType"));
        routes.put("getBatchValidation", get("/batches/:batchId/validation"));
        routes.put("getBatchEstimate", get("/batches/:batchId/estimate"));
        routes.put("submitBatch", post("/batches/:batchId/submit").withRequired("confirmEstimate",
                "estimateAmountMinor"));
        routes.put("cancelBatch", post("/batches/:batchId/cancel").withOptional("reason"));
        routes.put("listBatches", get("/batches").withQuery(PAGE_QUERY, "status"));
        routes.put("getBatch", get("/batches/:batchId"));
        routes.put("listBatchResults", get("/batches/:batchId/results").withQuery(PAGE_QUERY, "decision", "tier",
                "group", "listId", "basis", "customerReference", "status"));
        routes.put("getBatchResultRow", get("/batches/:batchId/results/:rowNo"));
        routes.put("getBatchReportUrl", get("/batches/:batchId/reports/:format").withQuery("lang"));
        routes.put("eraseBatch", Route.of("DELETE", BASE + "/batches/:batchId").withOptional("reason"));
        routes.put("getBatchErasureCertificate", get("/batches/:batchId/erasure-certificate"));
        ROUTES = Collections.unmodifiableMap(routes);
    }

    private SanctionRoutes() {
    }

    /**
     * @param name a route name, e.g. {@code screenName}
     * @return the route
     * @throws IllegalArgumentException for an unknown name
     */
    public static Route route(String name) {
        Route route = ROUTES.get(name);
        if (route == null) {
            throw new IllegalArgumentException("Unknown sanction route " + name);
        }
        return route;
    }

    private static Route screening(String path) {
        return Route.of("POST", BASE + path).asScreening();
    }

    private static Route get(String path) {
        return Route.of("GET", BASE + path);
    }

    private static Route post(String path) {
        return Route.of("POST", BASE + path);
    }
}
