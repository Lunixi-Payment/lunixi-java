package com.lunixi.sdk.fraud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import com.lunixi.sdk.LunixiClient;
import com.lunixi.sdk.LunixiConfig;
import com.lunixi.sdk.auth.Ed25519KeyPair;
import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.http.RoutePage;
import com.lunixi.sdk.support.RecordingTransport;

class FraudHistoryImportsClientTest {

    private static final String BASE_URL = "https://gateway.invalid";
    private static final String BASE = BASE_URL + "/api/v1/fraud/history-imports";
    private static final String JOB_ID = "6c1f0e2a-8b4d-4f3e-9a7c-1d2e3f4a5b6c";
    private static final String ACTOR = "ops.jane";
    private static final String BATCH_RESULT = "{\"success\":true,\"data\":{\"kind\":\"labels\",\"received\":2,"
            + "\"inserted\":1,\"deduplicated\":0,\"rejected\":1,\"rejections\":[{\"index\":1,\"ref\":\"e-2\","
            + "\"code\":\"FRAUD_HISTORY_IMPORT_LABEL_REFERENCE_NOT_FOUND\"}],\"replayed\":false}}";

    private RecordingTransport transport;
    private FraudHistoryImportsClient imports;

    @BeforeEach
    void setUp() {
        transport = new RecordingTransport("/api/v1/auth/token", String.join("_", "at", "test", "0123456789"));
        LunixiClient client = LunixiClient.create(LunixiConfig.builder()
                .baseUrl(BASE_URL)
                .keyId("kid_test_1")
                .privateKey(Ed25519KeyPair.generate().privateKeyPem())
                .environment(LunixiConfig.Environment.TEST)
                .transport(transport)
                .maxRetries(1)
                .build());
        imports = client.fraud().historyImports();
    }

    private static Map<String, Object> job(String key, Object value) {
        Map<String, Object> job = new LinkedHashMap<>();
        job.put("rangeFrom", "2025-12-01T00:00:00Z");
        if (key != null) {
            job.put(key, value);
        }
        return job;
    }

    private static Map<String, Object> label(String key, Object value) {
        Map<String, Object> label = new LinkedHashMap<>();
        label.put("eventId", "e-1");
        label.put("label", "fraud");
        if (key != null) {
            label.put(key, value);
        }
        return label;
    }

    private static List<Map<String, Object>> rows(int count) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            rows.add(Map.of("eventId", "e-" + i, "label", "legit"));
        }
        return rows;
    }

    @Test
    @DisplayName("create: gövde, X-Actor-Id ve Idempotency-Key ile gider")
    void createSendsTheBodyActorAndIdempotencyKey() {
        transport.enqueue(200, "{\"success\":true,\"data\":{\"id\":\"" + JOB_ID + "\",\"status\":\"OPEN\"}}");
        Map<String, Object> job = job("kinds", List.of("events", "labels"));
        job.put("cutoverAt", "2026-12-01T00:00:00+03:00");
        job.put("label", "Legacy import");
        assertEquals(JOB_ID, imports.create(job, ACTOR, "hist-import-job-0001").get("id"));
        RecordingTransport.Call call = transport.onlyApiCall();
        assertEquals("POST", call.method);
        assertEquals(BASE, call.url);
        assertEquals(ACTOR, call.headers.get("X-Actor-Id"));
        assertEquals("hist-import-job-0001", call.headers.get("Idempotency-Key"));
        assertTrue(call.body.contains("\"kinds\":[\"events\",\"labels\"]"), call.body);
    }

    @Test
    @DisplayName("okuma uçları aktörsüz, sayfa sorgusuyla gider")
    void readsSendThePageQueryWithoutActor() {
        transport.enqueue(200, "{\"success\":true,\"data\":{\"id\":\"" + JOB_ID + "\",\"status\":\"SEALED\"}}");
        transport.enqueue(200, "{\"success\":true,\"data\":[{\"id\":\"" + JOB_ID + "\"}],"
                + "\"pageInfo\":{\"hasMore\":true,\"nextCursor\":\"c2\",\"totalCount\":3}}");
        transport.enqueue(200, "{\"success\":true,\"data\":[{\"kind\":\"labels\",\"code\":\"FRAUD_HISTORY_IMPORT_LABEL_REFERENCE_NOT_FOUND\"}],"
                + "\"pageInfo\":{\"hasMore\":false,\"nextCursor\":null}}");
        assertEquals("SEALED", imports.get(JOB_ID).get("status"));
        RoutePage jobs = imports.list(20, "c1", "SEALED");
        assertEquals(1, jobs.items().size());
        assertTrue(jobs.hasMore());
        assertEquals("c2", jobs.nextCursor().orElseThrow());
        RoutePage rejections = imports.listRejections(JOB_ID, 500, "120");
        assertFalse(rejections.hasMore());
        List<RecordingTransport.Call> calls = transport.apiCalls();
        assertEquals(BASE + "/" + JOB_ID, calls.get(0).url);
        assertEquals(BASE + "?limit=20&cursor=c1&status=SEALED", calls.get(1).url);
        assertEquals(BASE + "/" + JOB_ID + "/rejections?limit=500&cursor=120", calls.get(2).url);
        for (RecordingTransport.Call call : calls) {
            assertEquals("GET", call.method);
            assertNull(call.headers.get("X-Actor-Id"));
        }
    }

    @Test
    @DisplayName("parti ve iş uçları belgelenen yol ve X-Actor-Id ile gider")
    void batchesAndActionsUseTheDocumentedPathAndActor() {
        for (int i = 0; i < 8; i++) {
            transport.enqueue(200, BATCH_RESULT);
        }
        imports.recordEvents(JOB_ID, 1, List.of(Map.of("eventId", "e-1", "anyLiveField", true)), ACTOR, "hist-import-batch-0001");
        imports.recordLabels(JOB_ID, 2, List.of(label(null, null)), ACTOR);
        imports.recordListEntries(JOB_ID, 3, List.of(Map.of("ref", "r-1", "listType", "block")), ACTOR);
        imports.recordCustomerProfiles(JOB_ID, 4, List.of(Map.of("ref", "p-1", "customerId", "c-1",
                "declaredMonthlyIncome", Map.of("amount", "2500000", "currency", "TRY"))), ACTOR);
        imports.seal(JOB_ID, ACTOR);
        imports.cancel(JOB_ID, ACTOR);
        imports.rollback(JOB_ID, ACTOR);
        imports.retryRebuild(JOB_ID, ACTOR);

        List<String> sent = new ArrayList<>();
        for (RecordingTransport.Call call : transport.apiCalls()) {
            sent.add(call.method + " " + call.url);
            assertEquals(ACTOR, call.headers.get("X-Actor-Id"));
        }
        String job = BASE + "/" + JOB_ID;
        assertEquals(List.of(
                "POST " + job + "/events",
                "POST " + job + "/labels",
                "POST " + job + "/list-entries",
                "POST " + job + "/customer-profiles",
                "POST " + job + "/seal",
                "POST " + job + "/cancel",
                "POST " + job + "/rollback",
                "POST " + job + "/retry-rebuild"), sent);
        List<RecordingTransport.Call> calls = transport.apiCalls();
        assertEquals("hist-import-batch-0001", calls.get(0).headers.get("Idempotency-Key"));
        assertTrue(calls.get(0).body.startsWith("{\"batchSeq\":1,\"events\":["), calls.get(0).body);
        assertTrue(calls.get(2).body.contains("\"entries\":["), calls.get(2).body);
        assertTrue(calls.get(3).body.contains("\"profiles\":["), calls.get(3).body);
        assertTrue(calls.get(4).body == null || calls.get(4).body.isEmpty(), calls.get(4).body);
    }

    @Test
    @DisplayName("upload: partilere böler, sırayla numaralar ve özeti toplar")
    void uploadSplitsIntoBatchesAndSumsTheResults() {
        transport.enqueue(200, BATCH_RESULT);
        transport.enqueue(200, BATCH_RESULT);
        transport.enqueue(200, BATCH_RESULT);
        Map<String, Object> summary = imports.upload(JOB_ID, "labels", rows(2001), ACTOR, 5);
        assertEquals(3, summary.get("batches"));
        assertEquals(7, summary.get("lastBatchSeq"));
        assertEquals(6L, summary.get("received"));
        assertEquals(3L, summary.get("inserted"));
        assertEquals(3L, summary.get("rejected"));
        List<?> rejections = (List<?>) summary.get("rejections");
        assertEquals(3, rejections.size());
        assertEquals(6, ((Map<?, ?>) rejections.get(1)).get("batchSeq"));
        assertEquals("FRAUD_HISTORY_IMPORT_LABEL_REFERENCE_NOT_FOUND", ((Map<?, ?>) rejections.get(1)).get("code"));
        List<RecordingTransport.Call> calls = transport.apiCalls();
        assertEquals(3, calls.size());
        assertTrue(calls.get(0).body.startsWith("{\"batchSeq\":5,"), calls.get(0).body);
        assertTrue(calls.get(2).body.startsWith("{\"batchSeq\":7,"), calls.get(2).body);
        assertFalse(calls.get(0).headers.containsKey("Idempotency-Key"));
    }

    @Test
    @DisplayName("geçersiz actorId istekten ÖNCE reddedilir")
    void writesRequireAValidActorId() {
        for (String actorId : new String[] {null, "", "a:b", "x".repeat(65)}) {
            ConfigurationException error = assertThrows(ConfigurationException.class,
                    () -> imports.create(job(null, null), actorId));
            assertTrue(error.getMessage().contains("X-Actor-Id"));
            assertThrows(ConfigurationException.class, () -> imports.seal(JOB_ID, actorId));
            assertThrows(ConfigurationException.class,
                    () -> imports.recordLabels(JOB_ID, 1, List.of(label(null, null)), actorId));
            assertThrows(ConfigurationException.class, () -> imports.upload(JOB_ID, "labels", rows(1), actorId));
        }
        assertEquals(0, transport.apiCalls().size());
    }

    @Test
    @DisplayName("sözleşme yerelde denetlenir")
    void theContractIsValidatedLocally() {
        Map<String, Executable> cases = new LinkedHashMap<>();
        cases.put("rangeFrom", () -> imports.create(job("rangeFrom", "2025-12-01T00:00:00"), ACTOR));
        cases.put("cutoverAt", () -> imports.create(job("cutoverAt", "2026-12-01"), ACTOR));
        cases.put("kinds", () -> imports.create(job("kinds", List.of()), ACTOR));
        cases.put("kinds ", () -> imports.create(job("kinds", List.of("payments")), ACTOR));
        cases.put("label", () -> imports.create(job("label", "x".repeat(121)), ACTOR));
        cases.put("merchantId", () -> imports.create(job("merchantId", "m"), ACTOR));
        cases.put("jobId", () -> imports.get("not-a-uuid"));
        cases.put("jobId ", () -> imports.seal("../x", ACTOR));
        cases.put("batchSeq", () -> imports.recordLabels(JOB_ID, 0, List.of(label(null, null)), ACTOR));
        cases.put("1-1000", () -> imports.recordLabels(JOB_ID, 1, List.of(), ACTOR));
        cases.put("1-1000 ", () -> imports.recordLabels(JOB_ID, 1, rows(1001), ACTOR));
        cases.put("1-500", () -> imports.recordEvents(JOB_ID, 1, rows(501), ACTOR));
        cases.put("score", () -> imports.recordLabels(JOB_ID, 1, List.of(label("score", 1)), ACTOR));
        cases.put("declaredMonthlyIncome", () -> imports.recordCustomerProfiles(JOB_ID, 1,
                List.of(Map.of("ref", "p-1", "declaredMonthlyIncome", Map.of("amount", 2500000, "currency", "TRY"))),
                ACTOR));
        cases.put("expectedMonthlyVolume", () -> imports.recordCustomerProfiles(JOB_ID, 1,
                List.of(Map.of("ref", "p-1", "expectedMonthlyVolume", Map.of("amount", "01", "currency", "TRY"))),
                ACTOR));
        cases.put("kind", () -> imports.upload(JOB_ID, "payments", rows(1), ACTOR));
        cases.put("rows", () -> imports.upload(JOB_ID, "labels", List.of(), ACTOR));
        cases.put("limit", () -> imports.list(101, null, null));
        cases.put("status", () -> imports.list(null, null, "PENDING"));
        cases.put("limit ", () -> imports.listRejections(JOB_ID, 501, null));
        cases.put("cursor", () -> imports.listRejections(JOB_ID, null, "abc"));
        cases.forEach((match, call) -> {
            ConfigurationException error = assertThrows(ConfigurationException.class, call, match);
            assertTrue(error.getMessage().contains(match.trim()), match + " → " + error.getMessage());
        });
        assertEquals(0, transport.apiCalls().size());
    }

    @Test
    @DisplayName("değerler gateway sözleşmesiyle aynı")
    void valuesMatchTheGatewayContract() {
        assertEquals(List.of("events", "labels", "list_entries", "customer_profiles"), HistoryImportValues.KINDS);
        assertEquals(7, HistoryImportValues.STATUSES.size());
        assertEquals(List.of("fraud", "legit", "loss_non_fraud"), HistoryImportValues.LABEL_OUTCOMES);
        assertEquals(List.of("block", "trusted"), HistoryImportValues.LIST_TYPES);
        assertEquals(500, HistoryImportValues.MAX_EVENTS_PER_BATCH);
        assertEquals(1_000, HistoryImportValues.MAX_LABELS_PER_BATCH);
        assertEquals(13, HistoryImportValues.MAX_DEPTH_MONTHS);
        assertEquals(List.of("field_missing"), FraudDecisionWarningValues.CODES);
        assertEquals(7, FraudDecisionWarningValues.AFFECTS.size());
    }

    @Test
    @DisplayName("FraudDecision.warnings: uyarıları okur, yoksa boş liste")
    void decisionWarningsAreTyped() {
        FraudDecision decision = new FraudDecision(Map.of("decision", "allow", "warnings", List.of(
                Map.of("code", "field_missing", "field", "customer.id", "affects", "customer_history"),
                "not-an-object")));
        assertEquals(List.of(new FraudDecisionWarning("field_missing", "customer.id", "customer_history")),
                decision.warnings());
        assertTrue(new FraudDecision(Map.of("decision", "allow")).warnings().isEmpty());
    }
}
