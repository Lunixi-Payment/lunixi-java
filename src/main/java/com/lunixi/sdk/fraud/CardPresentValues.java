package com.lunixi.sdk.fraud;

import java.util.ArrayList;
import java.util.List;

/**
 * Card-present (physical POS) wire values.
 *
 * <p>Terminal, store, cashier and card-reading details travel with the decision request in {@code pointOfSale} (with
 * channel {@code card_present}) and flat on an ingested event. Every field is optional. A value outside a dictionary is
 * dropped from a decision request (the decision still runs) and is a {@code 400} at event ingest.
 *
 * <p>There is no field for a card number, track data, PIN block or CVV, and none must be sent: identify the card with
 * your own digest or token ({@code payment.cardFingerprint}). Ids are letters, digits and {@code . _ : @ / -} (1-128
 * characters); the terminal software version is letters, digits and {@code . _ + -} (1-64); amounts are minor-unit
 * integer strings with a currency. The same lists as the Node SDK's {@code card-present-values.js}.
 */
public final class CardPresentValues {

    /** Channel of a card-present decision request. */
    public static final String CARD_PRESENT_CHANNEL = "card_present";

    /** Card-present operation kinds ({@code operationKind}). */
    public static final List<String> POS_OPERATION_KINDS = List.of(
            "pos_sale", "pos_preauth", "pos_preauth_close", "pos_void", "pos_refund", "pos_unmatched_refund");

    /** Payment instrument; separates cards from non-card instruments. */
    public static final List<String> POS_PAYMENT_INSTRUMENTS = List.of(
            "card", "meal_card", "gift_card", "city_card", "qr", "wallet", "cash", "bank_transfer", "other");

    /** How the card was read at the terminal. */
    public static final List<String> POS_ENTRY_MODES = List.of("chip", "contactless", "swipe", "manual", "qr", "other");

    /** Cardholder verification method (CVM). */
    public static final List<String> POS_CARDHOLDER_VERIFICATIONS = List.of(
            "pin", "signature", "consumer_device", "none");

    /** Card type. */
    public static final List<String> POS_CARD_TYPES = List.of("credit", "debit", "prepaid");

    /** Terminal events at event ingest; not money movements. */
    public static final List<String> POS_TERMINAL_EVENT_TYPES = List.of(
            "terminal_relocated", "terminal_bank_list_changed", "terminal_software_changed", "terminal_went_offline",
            "terminal_came_online", "terminal_paired", "terminal_pairing_rejected", "terminal_key_rotated");

    /** Cashier events at event ingest. */
    public static final List<String> POS_CASHIER_EVENT_TYPES = List.of("cashier_login_failed", "cashier_locked");

    /** The bank's end-of-day versus your system; needs {@code settlement.bankCount} or {@code bankAmount}. */
    public static final String POS_SETTLEMENT_EVENT_TYPE = "settlement_reported";

    /** Every card-present context event type accepted by event ingest. */
    public static final List<String> POS_CONTEXT_EVENT_TYPES = contextEventTypes();

    /** Keys of {@code pointOfSale}. */
    public static final List<String> POINT_OF_SALE_FIELDS = List.of(
            "terminalId", "terminalLocation", "storeId", "registerId", "cashierId", "timezone", "paymentInstrument",
            "entryMode", "cardholderVerification", "offlineApproved", "fallbackUsed", "cardType", "cardDomestic",
            "terminalSoftwareVersion", "original");

    /** Keys of {@code pointOfSale.terminalLocation}. */
    public static final List<String> POINT_OF_SALE_LOCATION_FIELDS = List.of("country", "city", "district");

    /** Keys of {@code original}: the original transaction of a refund, void or pre-authorization close. */
    public static final List<String> POINT_OF_SALE_ORIGINAL_FIELDS = List.of(
            "paymentId", "transactionRef", "occurredAt", "amount", "currency", "terminalId", "storeId", "cashierId",
            "cardFingerprint");

    /** Card-present fields that sit flat on an ingested event. */
    public static final List<String> POS_EVENT_FIELDS = List.of(
            "terminalCountry", "terminalCity", "terminalDistrict", "terminalTimezone", "terminalSoftwareVersion",
            "storeId", "registerId", "cashierId", "paymentInstrument", "entryMode", "cardholderVerification",
            "offlineApproved", "fallbackUsed", "cardType", "cardDomestic", "cardCountry", "original", "settlement");

    /** Keys of an event's {@code settlement} object. */
    public static final List<String> POS_SETTLEMENT_FIELDS = List.of(
            "businessDate", "bankCount", "bankAmount", "systemCount", "systemAmount", "currency");

    private CardPresentValues() {
    }

    private static List<String> contextEventTypes() {
        List<String> all = new ArrayList<>(POS_TERMINAL_EVENT_TYPES);
        all.addAll(POS_CASHIER_EVENT_TYPES);
        all.add(POS_SETTLEMENT_EVENT_TYPE);
        return List.copyOf(all);
    }
}
