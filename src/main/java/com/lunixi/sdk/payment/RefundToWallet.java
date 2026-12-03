package com.lunixi.sdk.payment;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.lunixi.sdk.exception.ConfigurationException;

/**
 * Refund to wallet: {@code POST /api/v1/payments/{id}/refund-to-wallet} and the read-only
 * {@code POST /api/v1/payments/{id}/refund-to-wallet/eligibility} (permission {@code payment:refund-to-wallet},
 * signed). Source of truth: nest-payment-gateway {@code payments/controllers/refund-to-wallet.controller.ts},
 * {@code payments/dtos/refund-to-wallet.dto.ts} and {@code libs/proto/payment/payment-mgmt.proto}.
 */
public final class RefundToWallet {

    /** Body members of {@link PaymentsClient#refundToWallet} (gateway {@code RefundToWalletDto}). */
    public static final List<String> FIELDS = List.of("amount", "reason", "programId", "customerId");
    /** Body members of {@link PaymentsClient#refundToWalletEligibility} (gateway {@code RefundToWalletEligibilityDto}). */
    public static final List<String> ELIGIBILITY_FIELDS = List.of("customerId", "programId");
    /** A payment paid with the wallet is refunded only in full: a partial refund is answered with this code. */
    public static final String WALLET_PARTIAL_REFUND_UNSUPPORTED = "payment.refund.wallet_partial_unsupported";

    /** {@code matchStrength} of an eligibility answer. */
    public static final class MatchStrength {
        /** Found by your {@code customerId} inside the wallet program. */
        public static final String STRONG = "STRONG";
        /** Found only by the phone recorded on the order. */
        public static final String WEAK = "WEAK";
        public static final String NONE = "NONE";
        public static final List<String> ALL = List.of(STRONG, WEAK, NONE);

        private MatchStrength() {
        }
    }

    /** {@code matchedBy} of an eligibility answer. */
    public static final class MatchedBy {
        public static final String CUSTOMER_ID = "CUSTOMER_ID";
        public static final String PHONE = "PHONE";
        public static final String NONE = "NONE";
        public static final List<String> ALL = List.of(CUSTOMER_ID, PHONE, NONE);

        private MatchedBy() {
        }
    }

    /** {@code reason} of an eligibility answer. */
    public static final class EligibilityReason {
        public static final String MATCHED = "MATCHED";
        /** No {@code customerId} and no phone on the order. */
        public static final String NO_CANDIDATE = "NO_CANDIDATE";
        public static final String NOT_FOUND = "NOT_FOUND";
        /** The wallet could not be asked; the refund would go to the card. */
        public static final String LOOKUP_UNAVAILABLE = "LOOKUP_UNAVAILABLE";
        /** Marketplace / split payments are refunded to the card. */
        public static final String MARKETPLACE_EXCLUDED = "MARKETPLACE_EXCLUDED";
        /** Only a LIVE payment can be refunded to a wallet. */
        public static final String WALLET_REQUIRES_LIVE_PAYMENT = "WALLET_REQUIRES_LIVE_PAYMENT";
        public static final List<String> ALL = List.of(MATCHED, NO_CANDIDATE, NOT_FOUND, LOOKUP_UNAVAILABLE,
                MARKETPLACE_EXCLUDED, WALLET_REQUIRES_LIVE_PAYMENT);

        private EligibilityReason() {
        }
    }

    private RefundToWallet() {
    }

    /**
     * The checked body: only {@code allowed} members, {@code amount} a positive canonical minor-unit string, every
     * other member a non-empty string. Nothing is sent when a member is refused.
     */
    static Map<String, Object> body(Map<String, ?> request, List<String> allowed, String operation) {
        Map<String, Object> body = new LinkedHashMap<>();
        if (request == null) {
            return body;
        }
        List<String> unknown = request.keySet().stream().filter(key -> !allowed.contains(key)).toList();
        if (!unknown.isEmpty()) {
            throw new ConfigurationException(operation + " does not accept " + String.join(", ", unknown) + " (only "
                    + String.join(", ", allowed) + "; the gateway rejects unknown fields).");
        }
        for (String field : allowed) {
            Object value = request.get(field);
            if (value == null) {
                continue;
            }
            if ("amount".equals(field)) {
                boolean positive;
                try {
                    positive = Money.integer(value) >= 1;
                } catch (IllegalArgumentException invalid) {
                    positive = false;
                }
                if (!positive) {
                    throw new ConfigurationException(operation + ".amount must be a positive canonical minor-unit string.");
                }
                body.put("amount", value);
                continue;
            }
            if (!(value instanceof String text) || text.isBlank()) {
                throw new ConfigurationException(operation + "." + field + " must be a non-empty string.");
            }
            body.put(field, text);
        }
        return body;
    }
}
