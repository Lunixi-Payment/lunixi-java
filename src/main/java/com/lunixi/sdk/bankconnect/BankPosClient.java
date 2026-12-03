package com.lunixi.sdk.bankconnect;

import java.util.List;
import java.util.Map;

import com.lunixi.sdk.http.Envelope;
import com.lunixi.sdk.internal.ApiClient;
import com.lunixi.sdk.internal.Checks;
import com.lunixi.sdk.internal.CursorPages;
import com.lunixi.sdk.internal.RequestOptions;

/**
 * POS accounts ({@code /api/v1/bank-connect/pos-accounts}), {@code client.bankConnect().posAccounts()}: your merchant
 * (acquiring) records at a connected bank — merchant accounts, terminals, POS transactions, the value date calendar
 * and the end-of-day summary.
 *
 * <p>These are the bank's records: every terminal of yours at the bank is included (other devices, virtual POS,
 * e-commerce). They are read only on a connection whose {@code capabilities} has
 * {@link BankConnectValues.Capability#POS_ACQUIRING}. Card numbers are masked; amounts are minor-unit strings; a
 * field without a value is {@code null}.
 *
 * <p>Scopes: {@code bank-connect:view} for accounts, terminals and {@link #requestSync};
 * {@code bank-connect:transactions:view} for transactions, the statement and the day summary. Every call is signed,
 * reads included. 404 {@code bank_connect.acquiring_account.not_found} for an unknown POS account; 400
 * {@code bank_connect.acquiring.range_invalid} for a range the service rejects. Filters
 * ({@link BankConnectValues#POS_FILTERS}) are checked before anything is sent. A closed day is reported by the
 * {@link BankPosEvents#DAY_CLOSED} webhook ({@link BankPosDayClosed}).
 */
public final class BankPosClient {

    private static final String BASE = "/api/v1/bank-connect/pos-accounts";

    private final ApiClient api;

    BankPosClient(ApiClient api) {
        this.api = api;
    }

    /** @return the first page of your POS accounts */
    public BankConnectPage listAccounts() {
        return listAccounts(Map.of());
    }

    /**
     * Your POS accounts ({@code GET /pos-accounts}). Filters: {@code limit}, {@code cursor}, {@code connectionId}.
     * Each is {@code {acquiringAccountId, connectionId, environment, bankId, eftCode, bankName, merchantNumber, name,
     * status, currency, settlementAccountId, terminalCount, firstSeenAt, lastSeenAt, lastSyncedAt, todayCount,
     * todayAmountMinor}} ({@code status}: {@link BankConnectValues.PosRecordStatus}).
     */
    public BankConnectPage listAccounts(Map<String, ?> filters) {
        return list("", filters, "listPosAccounts");
    }

    /** Every POS account matching the filters, following the cursors. */
    public Iterable<Map<String, Object>> iterateAccounts(Map<String, ?> filters) {
        return CursorPages.iterate(filters, this::listAccounts, BankConnectPage::items,
                BankConnectPage::continuation);
    }

    /** One POS account; 404 {@code bank_connect.acquiring_account.not_found} for an unknown one. */
    public Map<String, Object> getAccount(String posAccountId) {
        return read(accountPath(posAccountId));
    }

    /** @return the first page of the POS account's terminals */
    public BankConnectPage listTerminals(String posAccountId) {
        return listTerminals(posAccountId, Map.of());
    }

    /**
     * The POS account's terminals ({@code GET /pos-accounts/{posAccountId}/terminals}). Filters: {@code limit},
     * {@code cursor}. Each is {@code {acquiringTerminalId, acquiringAccountId, terminalNumber, name, status,
     * firstSeenAt, lastSeenAt}}.
     */
    public BankConnectPage listTerminals(String posAccountId, Map<String, ?> filters) {
        return list(accountPath(posAccountId) + "/terminals", filters, "listPosTerminals");
    }

    /** Every terminal of the POS account, following the cursors. */
    public Iterable<Map<String, Object>> iterateTerminals(String posAccountId, Map<String, ?> filters) {
        return CursorPages.iterate(filters, page -> listTerminals(posAccountId, page), BankConnectPage::items,
                BankConnectPage::continuation);
    }

    /** @return the first page of the POS account's transactions (the last 30 days) */
    public BankConnectPage listTransactions(String posAccountId) {
        return listTransactions(posAccountId, Map.of());
    }

    /**
     * POS transactions ({@code GET /pos-accounts/{posAccountId}/transactions}, scope
     * {@code bank-connect:transactions:view}).
     *
     * <p>{@code from} (inclusive) / {@code to} (exclusive) filter on the transaction time: an {@code Instant}, an
     * {@code OffsetDateTime} or an ISO-8601 string with a time zone, at most 92 days apart; without them the last 30
     * days. {@code type} takes one value or a list of {@link BankConnectValues.PosTransactionType}. {@code cardBrand}
     * is 1–16 letters (VISA, MASTERCARD, TROY, AMEX). {@code minAmountMinor} / {@code maxAmountMinor} are inclusive,
     * non-negative minor-unit strings. {@code provisional} {@code true} returns only intraday rows, {@code false}
     * only final ones; an intraday row is updated in place by the bank's end-of-day record. Also {@code terminalId},
     * {@code limit}, {@code cursor}.
     */
    public BankConnectPage listTransactions(String posAccountId, Map<String, ?> filters) {
        String path = accountPath(posAccountId) + "/transactions";
        List<String> allowed = BankConnectValues.POS_FILTERS.get("listPosTransactions");
        Map<String, String> query = BankConnectRules.values(filters, allowed, "listPosTransactions");
        BankConnectRules.assertPosTransactionRules(filters, query);
        return new BankConnectPage(api.request("GET", BASE + path, null,
                BankConnectRules.query(filters, allowed, "listPosTransactions")));
    }

    /** Every POS transaction matching the filters, following the cursors. */
    public Iterable<Map<String, Object>> iterateTransactions(String posAccountId, Map<String, ?> filters) {
        return CursorPages.iterate(filters, page -> listTransactions(posAccountId, page), BankConnectPage::items,
                BankConnectPage::continuation);
    }

    /** @return the first page of the value date calendar (today to 60 days after today) */
    public BankConnectPage listStatement(String posAccountId) {
        return listStatement(posAccountId, Map.of());
    }

    /**
     * The value date calendar ({@code GET /pos-accounts/{posAccountId}/statement}, scope
     * {@code bank-connect:transactions:view}): amounts to be credited per value date (gross, commission, service fee,
     * net), oldest value date first. {@code from} / {@code to} are {@code YYYY-MM-DD} value dates, both inclusive;
     * without {@code from} today, without {@code to} 60 days after today. Also {@code terminalId}, {@code limit},
     * {@code cursor}.
     */
    public BankConnectPage listStatement(String posAccountId, Map<String, ?> filters) {
        return list(accountPath(posAccountId) + "/statement", filters, "listPosStatement");
    }

    /** Every value date line matching the filters, following the cursors. */
    public Iterable<Map<String, Object>> iterateStatement(String posAccountId, Map<String, ?> filters) {
        return CursorPages.iterate(filters, page -> listStatement(posAccountId, page), BankConnectPage::items,
                BankConnectPage::continuation);
    }

    /**
     * End-of-day status and totals of one day ({@code GET /pos-accounts/{posAccountId}/days/{businessDate}}, scope
     * {@code bank-connect:transactions:view}).
     *
     * @param posAccountId the POS account id
     * @param businessDate {@code YYYY-MM-DD}, Turkey time
     * @return {@code {acquiringAccountId, businessDate, status, attemptCount, lastErrorCode, saleCount,
     *         saleAmountMinor, refundCount, refundAmountMinor, netAmountMinor, commissionAmountMinor, currency,
     *         completedAt}} ({@code status}: {@link BankConnectValues.PosDayStatus})
     */
    public Map<String, Object> getDaySummary(String posAccountId, String businessDate) {
        String day = BankConnectRules.day(businessDate, "businessDate");
        return read(accountPath(posAccountId) + "/days/" + day);
    }

    /**
     * Brings the intraday read forward ({@code POST /pos-accounts/{posAccountId}/sync}, no body).
     * {@code SCHEDULED} with {@code scheduledAt} when the bank's read interval has not passed; a request while one is
     * waiting joins it ({@code coalesced: true}).
     *
     * @param posAccountId the POS account id
     * @return {@code {acquiringAccountId, syncStatus, scheduledAt, coalesced}}
     *         ({@code syncStatus}: {@link BankConnectValues.SyncStatus})
     */
    public Map<String, Object> requestSync(String posAccountId) {
        return Envelope.data(api.request("POST", BASE + accountPath(posAccountId) + "/sync", null, signed()));
    }

    private BankConnectPage list(String path, Map<String, ?> filters, String route) {
        return new BankConnectPage(api.request("GET", BASE + path, null,
                BankConnectRules.query(filters, BankConnectValues.POS_FILTERS.get(route), route)));
    }

    private Map<String, Object> read(String path) {
        return Envelope.data(api.request("GET", BASE + path, null, signed()));
    }

    private static RequestOptions signed() {
        return RequestOptions.builder().stepUp(true).build();
    }

    private static String accountPath(String posAccountId) {
        return "/" + BankConnectClient.encode(Checks.text(posAccountId, "posAccountId"));
    }
}
