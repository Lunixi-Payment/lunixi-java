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
import com.lunixi.sdk.support.RecordingTransport;

class FraudNamedListsClientTest {

    private static final String BASE_URL = "https://gateway.invalid";
    private static final String BASE = BASE_URL + "/api/v1/fraud/named-lists";
    private static final String LIST_ID = "6c1f0e2a-8b4d-4f3e-9a7c-1d2e3f4a5b6c";
    private static final String ACTOR = "ops.jane";

    private RecordingTransport transport;
    private FraudNamedListsClient lists;

    @BeforeEach
    void setUp() {
        transport = new RecordingTransport("/api/v1/auth/token", "at_test_0123456789");
        LunixiClient client = LunixiClient.create(LunixiConfig.builder()
                .baseUrl(BASE_URL)
                .keyId("kid_test_1")
                .privateKey(Ed25519KeyPair.generate().privateKeyPem())
                .environment(LunixiConfig.Environment.TEST)
                .transport(transport)
                .maxRetries(1)
                .build());
        lists = client.fraud().namedLists();
    }

    private static Map<String, Object> list(String key, Object value) {
        Map<String, Object> list = new LinkedHashMap<>();
        list.put("slug", "vip_customers");
        list.put("label", "VIP");
        list.put("valueKind", "customer_id");
        if (key != null) {
            list.put(key, value);
        }
        return list;
    }

    private static Map<String, Object> item(String key, Object value) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("value", "x");
        if (key != null) {
            item.put(key, value);
        }
        return item;
    }

    @Test
    @DisplayName("list: lists dizisini okur, includeArchived yalnız true iken gönderilir")
    void listReadsTheListsArray() {
        transport.enqueue(200, "{\"success\":true,\"data\":{\"lists\":[{\"reference\":\"@list:vip_customers\"}]}}");
        transport.enqueue(200, "{\"success\":true,\"data\":{\"lists\":[]}}");
        assertEquals("@list:vip_customers", lists.list(false).get(0).get("reference"));
        assertTrue(lists.list(true).isEmpty());
        List<RecordingTransport.Call> calls = transport.apiCalls();
        assertEquals(BASE, calls.get(0).url);
        assertEquals(BASE + "?includeArchived=true", calls.get(1).url);
        assertNull(calls.get(0).headers.get("X-Actor-Id"));
    }

    @Test
    @DisplayName("yazma uçları belgelenen yöntem, yol ve X-Actor-Id ile gider")
    void writesUseTheDocumentedMethodPathAndActor() {
        for (int i = 0; i < 6; i++) {
            transport.enqueue(200, "{\"success\":true,\"data\":{\"id\":\"" + LIST_ID + "\",\"rows\":[]}}");
        }
        assertEquals(LIST_ID, lists.create(list(null, null), ACTOR).get("id"));
        lists.update(LIST_ID, Map.of("label", "VIP customers"), ACTOR);
        lists.archive(LIST_ID, ACTOR);
        lists.addItems(LIST_ID, List.of(Map.of("value", "C-10045", "note", "Corporate account"),
                Map.of("value", "C-10046", "expiresAt", "2027-06-30T00:00:00+03:00")), ACTOR, null);
        lists.addItems(LIST_ID, List.of(Map.of("value", "TR")), ACTOR, true);
        lists.removeItems(LIST_ID, List.of("C-10046"), null, ACTOR);

        List<String> sent = new ArrayList<>();
        for (RecordingTransport.Call call : transport.apiCalls()) {
            sent.add(call.method + " " + call.url);
            assertEquals(ACTOR, call.headers.get("X-Actor-Id"));
        }
        assertEquals(List.of(
                "POST " + BASE,
                "PATCH " + BASE + "/" + LIST_ID,
                "DELETE " + BASE + "/" + LIST_ID,
                "POST " + BASE + "/" + LIST_ID + "/items",
                "POST " + BASE + "/" + LIST_ID + "/items",
                "POST " + BASE + "/" + LIST_ID + "/items/remove"), sent);
        List<RecordingTransport.Call> calls = transport.apiCalls();
        assertTrue(calls.get(2).body == null || calls.get(2).body.isEmpty(), calls.get(2).body);
        assertFalse(calls.get(3).body.contains("dryRun"), calls.get(3).body);
        assertTrue(calls.get(4).body.contains("\"dryRun\":true"), calls.get(4).body);
        assertEquals("{\"values\":[\"C-10046\"]}", calls.get(5).body);
    }

    @Test
    @DisplayName("listItems: sayfa sorgusunu aktörsüz gönderir")
    void listItemsSendsThePageQuery() {
        transport.enqueue(200, "{\"success\":true,\"data\":{\"items\":[],\"total\":0,\"limit\":100,\"offset\":200}}");
        assertEquals(200, ((Number) lists.listItems(LIST_ID, 100, 200, "a@b.co").get("offset")).intValue());
        RecordingTransport.Call call = transport.onlyApiCall();
        assertEquals("GET", call.method);
        assertEquals(BASE + "/" + LIST_ID + "/items?limit=100&offset=200&search=a%40b.co", call.url);
        assertNull(call.headers.get("X-Actor-Id"));
    }

    @Test
    @DisplayName("geçersiz actorId istekten ÖNCE reddedilir")
    void writesRequireAValidActorId() {
        for (String actorId : new String[] {null, "", "a:b", "x".repeat(65)}) {
            ConfigurationException error = assertThrows(ConfigurationException.class,
                    () -> lists.create(list(null, null), actorId));
            assertTrue(error.getMessage().contains("X-Actor-Id"));
            assertThrows(ConfigurationException.class, () -> lists.archive(LIST_ID, actorId));
            assertThrows(ConfigurationException.class, () -> lists.addItems(LIST_ID, List.of(item(null, null)), actorId, null));
        }
        assertEquals(0, transport.apiCalls().size());
    }

    @Test
    @DisplayName("sözleşme yerelde denetlenir")
    void theContractIsValidatedLocally() {
        List<Map<String, Object>> tooMany = new ArrayList<>();
        for (int i = 0; i <= 5000; i++) {
            tooMany.add(Map.of("value", String.valueOf(i)));
        }
        Map<String, Executable> cases = new LinkedHashMap<>();
        cases.put("slug", () -> lists.create(list("slug", "VIP"), ACTOR));
        cases.put("slug ", () -> lists.create(list("slug", "1ab"), ACTOR));
        cases.put("valueKind", () -> lists.create(list("valueKind", "iban"), ACTOR));
        cases.put("label", () -> lists.create(list("label", "x".repeat(121)), ACTOR));
        cases.put("merchantId", () -> lists.create(list("merchantId", "m"), ACTOR));
        cases.put("label and/or", () -> lists.update(LIST_ID, Map.of(), ACTOR));
        cases.put("valueKind ", () -> lists.update(LIST_ID, Map.of("valueKind", "ip"), ACTOR));
        cases.put("UUID", () -> lists.update("not-a-uuid", Map.of("label", "A"), ACTOR));
        cases.put("1 to 5000", () -> lists.addItems(LIST_ID, List.of(), ACTOR, null));
        cases.put("1 to 5000 ", () -> lists.addItems(LIST_ID, tooMany, ACTOR, null));
        cases.put("note", () -> lists.addItems(LIST_ID, List.of(item("note", "n".repeat(201))), ACTOR, null));
        cases.put("expiresAt", () -> lists.addItems(LIST_ID, List.of(item("expiresAt", "soon")), ACTOR, null));
        cases.put("merchantId ", () -> lists.addItems(LIST_ID, List.of(item("merchantId", "m")), ACTOR, null));
        cases.put("together", () -> lists.removeItems(LIST_ID, null, null, ACTOR));
        cases.put("UUIDs", () -> lists.removeItems(LIST_ID, null, List.of("x"), ACTOR));
        cases.put("limit", () -> lists.listItems(LIST_ID, 501, null, null));
        cases.put("offset", () -> lists.listItems(LIST_ID, null, -1, null));
        cases.forEach((match, call) -> {
            ConfigurationException error = assertThrows(ConfigurationException.class, call, match);
            assertTrue(error.getMessage().contains(match.trim()), match + " → " + error.getMessage());
        });
        assertEquals(0, transport.apiCalls().size());
    }

    @Test
    @DisplayName("değerler gateway sözleşmesiyle aynı")
    void valuesMatchTheGatewayContract() {
        assertEquals(13, NamedListValues.VALUE_KINDS.size());
        assertEquals(List.of("email", "phone", "tc_number", "card_fingerprint"), NamedListValues.PERSONAL_DATA_KINDS);
        assertEquals(List.of("new", "duplicate_in_request", "already_listed", "invalid"), NamedListValues.ITEM_VERDICTS);
        assertEquals(List.of("invalid_value", "note_too_long", "invalid_expires_at"), NamedListValues.ITEM_REASONS);
        assertEquals(200, NamedListValues.MAX_LISTS_PER_MERCHANT);
        assertEquals(100_000, NamedListValues.MAX_ITEMS_PER_LIST);
        assertEquals(5_000, NamedListValues.MAX_ITEMS_PER_CALL);
        assertEquals("@list:", NamedListValues.REFERENCE_PREFIX);
    }
}
