package com.lunixi.sdk.bankconnect;

import java.util.List;
import java.util.Map;

import com.lunixi.sdk.exception.WebhookVerificationException;
import com.lunixi.sdk.internal.WebhookPayloads;
import com.lunixi.sdk.webhook.WebhookEvent;

/**
 * The {@code data} of a verified {@link BankPosEvents#DAY_CLOSED} webhook: a POS account's day closed. Only the
 * allow-listed fields ({@link #FIELDS}) are kept; amounts are minor-unit strings ({@code netAmountMinor} may be
 * negative). Sent once per POS account and day; dedupe on the event id.
 */
public final class BankPosDayClosed {

    /** The fields the gateway delivers; no other key is sent. */
    public static final List<String> FIELDS = List.of("acquiringAccountId", "connectionId", "bankEftCode", "bankName",
            "merchantNumber", "businessDate", "saleCount", "saleAmountMinor", "refundCount", "refundAmountMinor",
            "netAmountMinor", "commissionAmountMinor", "currency");

    private final String eventId;
    private final Map<String, Object> data;

    private BankPosDayClosed(String eventId, Map<String, Object> data) {
        this.eventId = eventId;
        this.data = data;
    }

    /**
     * @param event a webhook verified with {@link com.lunixi.sdk.webhook.WebhookVerifier}
     * @return the day data
     * @throws WebhookVerificationException when it is another event type or an amount is malformed
     */
    public static BankPosDayClosed fromEvent(WebhookEvent event) {
        Map<String, Object> data = WebhookPayloads.read(event, BankPosEvents.ALL, FIELDS,
                List.of("saleAmountMinor", "refundAmountMinor", "commissionAmountMinor"), "a POS account");
        Object net = data.get("netAmountMinor");
        if (net != null && !(net instanceof String text && text.matches("0|-?[1-9][0-9]{0,18}"))) {
            throw new WebhookVerificationException("'netAmountMinor' is not a minor-unit amount string.");
        }
        return new BankPosDayClosed(event.id(), data);
    }

    /** @return the event id */
    public String eventId() {
        return eventId;
    }

    /** @return the POS account id ({@code acquiringAccountId}) */
    public String posAccountId() {
        return string("acquiringAccountId");
    }

    /** @return the connection id */
    public String connectionId() {
        return string("connectionId");
    }

    /** @return the bank's EFT code */
    public String bankEftCode() {
        return string("bankEftCode");
    }

    /** @return the bank's name */
    public String bankName() {
        return string("bankName");
    }

    /** @return the merchant number at the bank */
    public String merchantNumber() {
        return string("merchantNumber");
    }

    /** @return the closed day, {@code YYYY-MM-DD} (Turkey time) */
    public String businessDate() {
        return string("businessDate");
    }

    /** @return the number of sales */
    public long saleCount() {
        return count("saleCount");
    }

    /** @return the sales total in minor units */
    public String saleAmountMinor() {
        return string("saleAmountMinor");
    }

    /** @return the number of refunds */
    public long refundCount() {
        return count("refundCount");
    }

    /** @return the refunds total in minor units */
    public String refundAmountMinor() {
        return string("refundAmountMinor");
    }

    /** @return the net amount in minor units (may be negative) */
    public String netAmountMinor() {
        return string("netAmountMinor");
    }

    /** @return the commission in minor units */
    public String commissionAmountMinor() {
        return string("commissionAmountMinor");
    }

    /** @return the currency */
    public String currency() {
        return string("currency");
    }

    /** @return the allow-listed {@code data} */
    public Map<String, Object> data() {
        return data;
    }

    private String string(String field) {
        return WebhookPayloads.string(data, field).orElse(null);
    }

    private long count(String field) {
        return data.get(field) instanceof Number number ? number.longValue() : 0L;
    }
}
