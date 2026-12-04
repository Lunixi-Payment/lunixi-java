package com.lunixi.sdk.bankconnect;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.http.Envelope;
import com.lunixi.sdk.http.Route;
import com.lunixi.sdk.internal.ApiClient;
import com.lunixi.sdk.internal.Checks;
import com.lunixi.sdk.internal.CursorPages;
import com.lunixi.sdk.internal.RequestOptions;

/**
 * Outgoing bank transfers ({@code /api/v1/bank-connect/transfers}), {@code client.bankConnect().transfers()}.
 *
 * <p>Available on a connection whose {@code capabilities} include {@code OUTGOING_TRANSFER}. Every route, reads
 * included, is signed and needs the {@code bank-connect:transfer} scope; the key must have an IP allowlist and the
 * request must come from a listed IP (403 {@code bank_connect.auth.ip_allowlist_required} /
 * {@code bank_connect.auth.ip_not_allowed}).
 *
 * <p>With an API key there is no e-mail code: the key's scope, the signature and the source IP approve the transfer,
 * so {@link #create} answers {@code SUBMITTED} and the transfer is queued for the bank. Follow it with {@link #get}
 * or the {@link BankTransferEvents} webhooks. The rail (own account, same bank, FAST or EFT) is set when the transfer
 * is created ({@code transfer.plannedRail}); {@link #preview} shows it beforehand. Lunixi does not check the
 * balance — the bank decides. Bodies and filters are checked against {@link BankTransferRoutes} before sending. When
 * you turned {@code OUTGOING_TRANSFER} off for the connection the answer is 409
 * {@link BankConnectErrorCode#CAPABILITY_DISABLED}.
 *
 * <p>The receiver is exactly one of ({@link BankTransferRoutes#RECEIVER_FIELDS}): {@code receiverIban} (a typed
 * IBAN), {@code recipientId} (a saved recipient, see {@link BankConnectClient#transferRecipients()}) or
 * {@code receiverAccountId} (your own account on the same connection: an internal transfer).
 */
public final class BankTransferClient {

    private final ApiClient api;

    BankTransferClient(ApiClient api) {
        this.api = api;
    }

    /**
     * Payment purpose codes the bank accepts on this connection ({@code GET /transfer-purposes}). Pass one as
     * {@code paymentPurpose} to {@link #create}; leave it out for the bank's default.
     *
     * @param connectionId the connection id
     * @return {@code {items: [{code, name, order}]}}
     */
    public Map<String, Object> listPurposes(String connectionId) {
        return Envelope.data(invoke(api, "listTransferPurposes", Map.of(),
                Map.of("connectionId", Checks.text(connectionId, "connectionId")), null, null));
    }

    /**
     * Route preview ({@code POST /transfers/preview}): which rail the transfer would take and when it arrives.
     * Stores nothing and sends nothing to the bank. {@code rail} {@code UNKNOWN}: the bank offers no preview; the
     * transfer can still be sent. Creating the transfer applies the same rule ({@code transfer.plannedRail}).
     *
     * @param request {@code accountId}, {@code amountMinor} (positive minor-unit string), exactly one receiver field
     *                ({@code receiverIban} | {@code recipientId} | {@code receiverAccountId}), optional
     *                {@code currency}
     * @return {@code {rail, arrival, receiverBank, receiverIbanMasked, ownAccount, fastStatus, notes}}
     *         ({@link BankConnectValues.TransferRail}, {@link BankConnectValues.TransferArrival},
     *         {@link BankConnectValues.FastStatus}, {@link BankConnectValues.TransferPreviewNote})
     */
    public Map<String, Object> preview(Map<String, ?> request) {
        Map<String, Object> body = checkBody("previewTransfer", request);
        checkReceiver("previewTransfer", body);
        checkCurrency(body);
        return Envelope.data(invoke(api, "previewTransfer", Map.of(), null, body, null));
    }

    /** Same as {@link #create(Map, String)} with a generated {@code Idempotency-Key}. */
    public Map<String, Object> create(Map<String, ?> request) {
        return create(request, null);
    }

    /**
     * Creates an outgoing transfer ({@code POST /transfers}, HTTP 201): {@code {transfer, stepUp, replayed}}.
     *
     * <p>The key is generated (UUID v4) when {@code null}; a network error or a 5xx is retried with the same key
     * (up to the configured {@code maxRetries}). Keep your own key (e.g. your payout id) to retry safely across
     * processes: the same key with the same body answers the existing transfer with {@code replayed: true}, the same
     * key with another body is 409 {@code bank_connect.transfer.idempotency_conflict}. The key used is also in
     * {@code transfer.idempotencyKey}.
     *
     * @param request        {@code accountId} (source account), exactly one receiver — {@code receiverIban} (TR IBAN,
     *                       at most 42 characters), {@code recipientId} (a saved recipient) or
     *                       {@code receiverAccountId} (your own account, internal transfer) —, {@code amountMinor}
     *                       (positive minor-unit string: {@code "150075"} = 1,500.75 TRY); {@code receiverName}
     *                       (2–140 characters) is required with {@code receiverIban}, otherwise the saved / account
     *                       name is used when left out; optional {@code currency} (TRY), {@code paymentPurpose},
     *                       {@code description} (at most 140 characters) and {@code saveRecipient}
     *                       ({@code Map.of()} or {@code Map.of("nickname", …)}: add or update the receiver in your
     *                       saved recipients once the bank accepts the transfer; ignored with
     *                       {@code receiverAccountId})
     * @param idempotencyKey 8–200 printable ASCII characters, or {@code null} to generate one
     * @return {@code {transfer, stepUp, replayed}}
     */
    public Map<String, Object> create(Map<String, ?> request, String idempotencyKey) {
        Map<String, Object> body = checkBody("createTransfer", request);
        checkTransferBody(body);
        return Envelope.data(invoke(api, "createTransfer", Map.of(), null, body, idempotencyKeyFor(idempotencyKey)));
    }

    /** @return the first page of transfers */
    public BankConnectPage list() {
        return list(Map.of());
    }

    /**
     * Transfers, newest first ({@code GET /transfers}). Filters: {@code accountId}, {@code status} (one or a list of
     * {@link BankConnectValues.TransferStatus}), {@code createdFrom} (inclusive) / {@code createdTo} (exclusive) as an
     * {@code Instant}, an {@code OffsetDateTime} or an ISO-8601 string, {@code limit} 1–100, {@code cursor}.
     */
    public BankConnectPage list(Map<String, ?> filters) {
        return new BankConnectPage(invoke(api, "listTransfers", Map.of(), query(filters, "listTransfers"), null,
                null));
    }

    /** Every transfer matching the filters, following the cursors. */
    public Iterable<Map<String, Object>> iterate(Map<String, ?> filters) {
        return CursorPages.iterate(filters, this::list, BankConnectPage::items, BankConnectPage::continuation);
    }

    /**
     * One transfer; 404 {@code bank_connect.transfer.not_found} for an unknown id. Besides the bank's {@code rail} it
     * carries {@code plannedRail} (the route chosen at creation, same rule as {@link #preview}),
     * {@code railFallbackFrom} ({@code FAST} when the receiving bank definitively rejected FAST and the transfer was
     * resent via EFT), {@code recipientId} (the saved recipient used) and {@code receiverAccountId} (the target of a
     * transfer between your own accounts); each is {@code null} when it does not apply.
     */
    public Map<String, Object> get(String transferId) {
        return Envelope.data(invoke(api, "getTransfer", Map.of("transferId", Checks.text(transferId, "transferId")),
                null, null, null));
    }

    // ── Shared with BankFxClient and BankTransferRecipientClient ─────────────────────────────────────────────────

    /** Sends one route of {@link BankTransferRoutes}, signed. */
    static Map<String, Object> invoke(ApiClient api, String routeName, Map<String, String> path,
                                      Map<String, String> query, Map<String, Object> body, String idempotencyKey) {
        Route route = BankTransferRoutes.route(routeName);
        RequestOptions.Builder options = RequestOptions.builder().stepUp(true);
        if (query != null) {
            query.forEach(options::query);
        }
        if (route.idempotencyKey()) {
            options.idempotencyKey(idempotencyKey);
        }
        return api.request(route.method(), route.fill(path), body, options.build());
    }

    /** A caller's key is checked; a missing one is generated (UUID v4). */
    static String idempotencyKeyFor(String value) {
        if (value == null || value.isEmpty()) {
            return UUID.randomUUID().toString();
        }
        if (!BankTransferRoutes.IDEMPOTENCY_KEY_PATTERN.matcher(value).matches()) {
            throw new ConfigurationException("idempotencyKey must be 8-200 printable ASCII characters (no spaces).");
        }
        return value;
    }

    /** Whitelists the body against the route: unknown or missing fields fail before sending. */
    static Map<String, Object> checkBody(String routeName, Map<String, ?> request) {
        if (request == null) {
            throw new ConfigurationException(routeName + " body must be an object (a map).");
        }
        Route route = BankTransferRoutes.route(routeName);
        Map<String, Object> body = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : Checks.plainMap(request, routeName + " body").entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if ("".equals(value)) {
                continue;
            }
            if (!route.bodyFields().contains(key)) {
                throw new ConfigurationException(routeName + " does not accept " + key
                        + " (the gateway rejects unknown fields with 400).");
            }
            body.put(key, BankTransferRoutes.AMOUNT_FIELDS.contains(key) ? Checks.minor(value, "'" + key + "'", true)
                    : value);
        }
        List<String> missing = new ArrayList<>();
        for (String key : route.required()) {
            if (!body.containsKey(key)) {
                missing.add(key);
            }
        }
        if (!missing.isEmpty()) {
            throw new ConfigurationException(routeName + " requires " + String.join(", ", missing) + ".");
        }
        for (String key : route.required()) {
            if (!BankTransferRoutes.AMOUNT_FIELDS.contains(key)) {
                body.put(key, requireText(key, body.get(key)));
            }
        }
        return body;
    }

    static void checkDescription(Object value) {
        if (!(value instanceof String text) || text.codePointCount(0, text.length())
                > BankTransferRoutes.DESCRIPTION_MAX) {
            throw new ConfigurationException("'description' must be a string of at most "
                    + BankTransferRoutes.DESCRIPTION_MAX + " characters.");
        }
    }

    static Map<String, String> query(Map<String, ?> filters, String routeName) {
        return BankConnectRules.values(filters, BankTransferRoutes.route(routeName).query(), routeName);
    }

    /**
     * Exactly one of {@link BankTransferRoutes#RECEIVER_FIELDS}, trimmed; a typed IBAN of at most 42 characters.
     *
     * @return the receiver field given
     */
    static String checkReceiver(String routeName, Map<String, Object> body) {
        List<String> given = new ArrayList<>();
        for (String field : BankTransferRoutes.RECEIVER_FIELDS) {
            if (body.containsKey(field)) {
                given.add(field);
            }
        }
        if (given.size() != 1) {
            throw new ConfigurationException(routeName + " takes exactly one of "
                    + String.join(", ", BankTransferRoutes.RECEIVER_FIELDS) + ".");
        }
        String field = given.get(0);
        String value = requireText(field, body.get(field));
        body.put(field, value);
        if ("receiverIban".equals(field) && value.length() > BankTransferRoutes.IBAN_MAX) {
            throw new ConfigurationException("'receiverIban' must be at most " + BankTransferRoutes.IBAN_MAX
                    + " characters.");
        }
        return field;
    }

    /** @return the trimmed name of {@link BankTransferRoutes#RECEIVER_NAME_MIN}–{@code MAX} characters */
    static String checkName(String field, Object value) {
        String name = requireText(field, value);
        int length = name.codePointCount(0, name.length());
        if (length < BankTransferRoutes.RECEIVER_NAME_MIN || length > BankTransferRoutes.RECEIVER_NAME_MAX) {
            throw new ConfigurationException("'" + field + "' must be " + BankTransferRoutes.RECEIVER_NAME_MIN + "-"
                    + BankTransferRoutes.RECEIVER_NAME_MAX + " characters.");
        }
        return name;
    }

    /** @return the trimmed nickname of at most {@link BankTransferRoutes#RECIPIENT_NICKNAME_MAX} characters */
    static String checkNickname(Object value) {
        if (!(value instanceof String text)) {
            throw nicknameError();
        }
        String nickname = text.trim();
        if (nickname.codePointCount(0, nickname.length()) > BankTransferRoutes.RECIPIENT_NICKNAME_MAX) {
            throw nicknameError();
        }
        return nickname;
    }

    private static ConfigurationException nicknameError() {
        return new ConfigurationException("'nickname' must be a string of at most "
                + BankTransferRoutes.RECIPIENT_NICKNAME_MAX + " characters.");
    }

    private static void checkCurrency(Map<String, Object> body) {
        if (body.containsKey("currency")) {
            body.put("currency", Checks.currency(body.get("currency"), "currency"));
        }
    }

    private static void checkTransferBody(Map<String, Object> body) {
        String receiver = checkReceiver("createTransfer", body);
        if ("receiverIban".equals(receiver) && !body.containsKey("receiverName")) {
            throw new ConfigurationException("createTransfer requires receiverName with receiverIban.");
        }
        if (body.containsKey("receiverName")) {
            body.put("receiverName", checkName("receiverName", body.get("receiverName")));
        }
        if (body.containsKey("saveRecipient")) {
            body.put("saveRecipient", saveRecipient(body.get("saveRecipient")));
        }
        checkCurrency(body);
        if (body.containsKey("paymentPurpose") && !(body.get("paymentPurpose") instanceof String purpose
                && BankTransferRoutes.PAYMENT_PURPOSE_PATTERN.matcher(purpose).matches())) {
            throw new ConfigurationException("'paymentPurpose' must be a code from listPurposes() (letters, digits, "
                    + "underscore; at most 64).");
        }
        if (body.containsKey("description")) {
            checkDescription(body.get("description"));
        }
    }

    /** {@code saveRecipient}: a map with an optional {@code nickname}; an empty nickname is left out. */
    private static Map<String, Object> saveRecipient(Object value) {
        if (!(value instanceof Map<?, ?> save) || save.keySet().stream().anyMatch(key -> !"nickname".equals(key))) {
            throw new ConfigurationException("'saveRecipient' must be an object with an optional nickname.");
        }
        Object nickname = save.get("nickname");
        Map<String, Object> out = new LinkedHashMap<>();
        if (nickname != null && !"".equals(nickname)) {
            out.put("nickname", checkNickname(nickname));
        }
        return out;
    }

    static String requireText(String key, Object value) {
        if (!(value instanceof String text) || text.isBlank()) {
            throw new ConfigurationException("'" + key + "' must be a non-empty string.");
        }
        return text.trim();
    }
}
