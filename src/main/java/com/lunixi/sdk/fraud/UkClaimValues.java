package com.lunixi.sdk.fraud;

import java.util.List;

/**
 * UK APP reimbursement claim — wire values of {@code POST /api/v1/fraud/uk-claims}
 * ({@link FraudUkClaimsClient#open}).
 *
 * <p>The gateway rejects an unknown key with {@code 400}; these lists let the SDK fail locally with the offending
 * key name. The same lists as the Node SDK's {@code uk-claim-values.js}.
 */
public final class UkClaimValues {

    /** Top-level fields of a claim. */
    public static final List<String> CLAIM_FIELDS = List.of(
            "role",
            "reportedAt",
            "externalClaimRef",
            "linkedClaimIds",
            "subMerchantRef",
            "victimRef",
            "payerType",
            "payerStaffCount",
            "payerTurnoverOrBalanceEurMinor",
            "payerAnnualIncomeGbpMinor",
            "reportedBy",
            "scamType",
            "currency",
            "counterpartyPspCode",
            "payments");

    /** Fields of one entry of {@code payments}. */
    public static final List<String> PAYMENT_FIELDS = List.of(
            "paymentRef",
            "fraudDecisionLogId",
            "traceId",
            "scheme",
            "executedAt",
            "amountMinor",
            "receivingPspCode",
            "payeeIban",
            "payeeSortCode",
            "payeeAccountNumber",
            "warningRecord",
            "delayRecord");

    /** {@code role}: your side of the payment. */
    public static final List<String> ROLES = List.of("sending", "receiving");

    /** {@code payerType}. */
    public static final List<String> PAYER_TYPES = List.of("individual", "micro_enterprise", "charity",
            "business_other");

    /** {@code reportedBy}. */
    public static final List<String> REPORTED_BY = List.of("victim", "agent");

    /** {@code scamType}. */
    public static final List<String> SCAM_TYPES = List.of(
            "impersonation_bank_police",
            "impersonation_other",
            "investment",
            "romance",
            "purchase",
            "advance_fee",
            "invoice_mandate",
            "ceo_fraud",
            "other");

    /** {@code payments[].scheme}. */
    public static final List<String> SCHEMES = List.of(
            "faster_payments",
            "chaps",
            "bacs",
            "sepa",
            "swift",
            "on_us",
            "card",
            "other");

    /** Deadline kinds carried by the {@link FraudEvents#UK_CLAIM_DEADLINE} webhook event. */
    public static final List<String> DEADLINE_KINDS = List.of("receiving_notify", "reimburse", "hard_close");

    private UkClaimValues() {
    }
}
