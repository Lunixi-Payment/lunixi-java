package com.lunixi.sdk.identity;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Value sets of the agent routes ({@code agents()}, {@code agentMandates()}, {@code agentConfirmationKeys()}), the
 * Node SDK's {@code IDENTITY_AGENT_*} lists and {@code IdentityAgentErrorCode}. Answers may carry values added later:
 * keep values you do not know.
 */
public final class IdentityAgentValues {

    /** Where the agent's request reached you ({@code surface}). */
    public static final List<String> SURFACES = List.of("api", "mcp");

    /** {@code context.productContext} of {@code agents().verify} and {@code scope.productContexts} of a mandate. */
    public static final List<String> PRODUCT_CONTEXTS = List.of("live_session", "payment_form",
            "hosted_payment_form", "kyc", "direct_api", "manual_review", "simulation");

    /**
     * {@code agent.classification}. {@code none} means no agent proof (not "a human"); {@code verification_failed}
     * is an answer, not an error.
     */
    public static final List<String> CLASSIFICATIONS = List.of("none", "suspected_agent", "declared_unverified",
            "verified_agent", "verification_failed");

    /** {@code agent.mandate.status} in the evidence. */
    public static final List<String> MANDATE_EVIDENCE_STATUSES = List.of("none", "valid", "exceeded", "expired",
            "revoked", "mismatch", "not_yet_valid");

    /** Stored status of a mandate (the {@code status} filter of {@code agentMandates().list}). */
    public static final List<String> MANDATE_STATUSES = List.of("active", "revoked", "exhausted", "expired");

    /** {@code agent.mandate.reason} and {@code mandateConsumption.outcome} (besides {@code allowed}). */
    public static final List<String> MANDATE_REASON_CODES = List.of("subject_mismatch", "revoked", "expired",
            "not_yet_valid", "exhausted", "agent_mismatch", "context_not_allowed", "recipient_not_allowed",
            "currency_mismatch", "per_transaction_limit", "count_limit", "total_limit", "not_found",
            "action_not_allowed", "tool_not_allowed", "audience_mismatch", "amount_missing", "data_scope_not_allowed",
            "instrument_not_allowed", "institution_not_allowed", "action_per_transaction_limit", "action_count_limit",
            "action_total_limit", "velocity_amount_limit", "velocity_count_limit", "confirmation_required");

    /**
     * {@code mandateConsumption.skippedReason} and {@code mandateReservation.skippedReason}: why the mandate was not
     * debited or held.
     */
    public static final List<String> CONSUMPTION_SKIP_REASONS = List.of("consume_not_requested",
            "mandate_not_provided", "agent_not_verified", "subject_ref_missing", "replay_unprotected");

    /**
     * {@code outcome} of {@code agents().commitReservation} / {@code releaseReservation}. With
     * {@code confirmation_required} (no confirmation sent) and {@code confirmation_invalid} (the assertion did not
     * verify; the reason is in {@code confirmationReason}) the hold stays open. {@code confirmed} is the outcome of
     * {@code agents().confirmReservation}: the assertion is recorded and the hold stays {@code reserved}.
     */
    public static final List<String> RESERVATION_OUTCOMES = List.of("committed", "released", "reservation_expired",
            "reservation_committed", "reservation_released", "amount_mismatch", "arguments_mismatch",
            "confirmation_required", "confirmation_invalid", "confirmed");

    /**
     * {@code reservationStatus} of a reservation (an open reservation past its expiry reads {@code expired}). The
     * {@code status} filter of {@code agentMandates().listReservations} takes the first four.
     */
    public static final List<String> RESERVATION_STATUSES = List.of("reserved", "committed", "released", "expired",
            "rejected");

    /**
     * {@code recommendation.decision} of {@code agents().verify} (and the {@code recommendation} filter of
     * {@code agents().listVerifications}). Advice about the agent's call only: it never starts or stops a payment and
     * is not a fraud decision; your own rule still decides.
     */
    public static final List<String> RECOMMENDATION_DECISIONS = List.of("allow", "deny", "require_confirmation");

    /** The agent policy you choose in the panel ({@code recommendation.policy}, {@code agents().getPolicy}). */
    public static final List<String> POLICY_PRESETS = List.of("strict", "balanced", "observe");

    /**
     * {@code recommendation.reasonCodes} (and {@code wouldDecideReasonCodes}); with {@code mandate_refused} the
     * mandate's own reason ({@link #MANDATE_REASON_CODES}) is listed too.
     */
    public static final List<String> RECOMMENDATION_REASON_CODES = List.of("agent_proof_failed",
            "agent_proof_missing", "mandate_not_provided", "mandate_refused", "confirmation_required");

    /**
     * Why a confirmation did not verify: {@code details.reason} of 400
     * {@link ErrorCode#MANDATE_CONFIRMATION_INVALID} on create, {@code confirmationReason} of a commit with
     * {@code outcome} {@code confirmation_invalid}.
     */
    public static final List<String> CONFIRMATION_REASON_CODES = List.of("challenge_not_found", "challenge_used",
            "challenge_expired", "challenge_purpose_mismatch", "challenge_binding_mismatch", "key_not_found",
            "key_revoked", "client_data_malformed", "client_data_type_mismatch", "client_data_challenge_mismatch",
            "origin_not_allowed", "authenticator_data_malformed", "rp_id_hash_mismatch", "user_not_present",
            "user_not_verified", "signature_invalid", "sign_count_regressed");

    /** {@code algorithm} of a confirmation key (WebAuthn COSE ES256 -7, RS256 -257, EdDSA -8). */
    public static final List<String> CONFIRMATION_ALGORITHMS = List.of("ES256", "RS256", "EdDSA");

    /** {@code status} of a confirmation key (and the filter of {@code agentConfirmationKeys().list}). */
    public static final List<String> CONFIRMATION_KEY_STATUSES = List.of("active", "revoked");

    /** Algorithms of {@code bodyDigest} and {@code bodyDigestAlgorithm} of {@code agents().verify}. */
    public static final List<String> CONTENT_DIGEST_ALGORITHMS = List.of("sha-256", "sha-512");

    /**
     * {@code agent.reasonCodes} when the agent's signature covers {@code content-digest} but the body could not be
     * bound to it.
     */
    public static final List<String> CONTENT_DIGEST_REASON_CODES = List.of("signature_content_digest_missing",
            "signature_content_digest_malformed", "signature_content_digest_algorithm_unsupported",
            "signature_body_digest_missing", "signature_body_digest_malformed",
            "signature_content_digest_algorithm_mismatch", "signature_content_digest_mismatch");

    /** Version of the action catalog below ({@code actionCatalogVersion} of a mandate with actions). */
    public static final int ACTION_CATALOG_VERSION = 1;

    /** Product families of the action catalog: the part of an action code before the dot. */
    public static final List<String> ACTION_FAMILIES = List.of("account", "transfer", "payee", "card", "payment",
            "wallet", "loan", "investment", "insurance", "open_banking", "commercial", "profile", "support");

    /**
     * Action codes of catalog version 1 ({@code <family>.<type>}), for {@code action} of {@code agents().verify} and
     * {@code actions[].code} of a mandate. The list is not closed: a well-formed code outside it and
     * {@code custom:<name>} are accepted too (see {@link #isActionCode(String)}).
     */
    public static final List<String> ACTIONS = List.of(
            "account.balance_read", "account.transactions_read", "account.statement_read", "account.details_read",
            "account.open", "account.close",
            "transfer.internal", "transfer.havale", "transfer.eft", "transfer.fast", "transfer.swift",
            "transfer.easy_address", "transfer.bulk",
            "payee.add", "payee.remove", "payee.standing_order_create", "payee.auto_payment_create",
            "payee.scheduled_transfer_create",
            "card.virtual_create", "card.status_change", "card.limit_change", "card.usage_settings_change",
            "card.installment", "card.cash_advance", "card.debt_payment",
            "payment.card", "payment.wallet", "payment.qr", "payment.bill", "payment.tax", "payment.institution",
            "payment.lottery", "payment.donation",
            "wallet.transfer", "wallet.withdraw_iban", "wallet.top_up", "wallet.points_spend",
            "loan.application", "loan.offer_read", "loan.drawdown", "loan.early_repayment", "loan.restructure",
            "loan.overdraft_limit_change",
            "investment.time_deposit_open", "investment.time_deposit_break", "investment.fund_trade",
            "investment.equity_trade", "investment.bond_trade", "investment.fx_trade", "investment.gold_trade",
            "investment.order_cancel",
            "insurance.quote_read", "insurance.policy_purchase", "insurance.policy_cancel",
            "insurance.pension_contribution_change",
            "open_banking.account_consent_grant", "open_banking.payment_consent_grant", "open_banking.consent_revoke",
            "commercial.cheque_book_request", "commercial.letter_of_guarantee", "commercial.collection",
            "commercial.supplier_payment", "commercial.payroll_payment",
            "profile.contact_change", "profile.credential_change", "profile.limit_setting_change",
            "profile.notification_change",
            "support.ticket_create", "support.dispute_create", "support.document_request");

    /** {@code actions[].attributes.nature} of an action outside the catalog. */
    public static final List<String> ACTION_NATURES = List.of("money_movement", "commitment", "setting_change",
            "data_read");

    /** {@code actions[].attributes.limitForms} of an action outside the catalog. */
    public static final List<String> ACTION_LIMIT_FORMS = List.of("amount", "count", "data_scope", "allow_list");

    /** {@code actions[].attributes.risk} of an action outside the catalog. */
    public static final List<String> ACTION_RISKS = List.of("low", "medium", "high");

    private static final Pattern ACTION_CODE = Pattern.compile(
            "^(?:[a-z][a-z0-9_]{0,31}\\.[a-z][a-z0-9_]{0,63}|custom:[a-z0-9][a-z0-9._-]{0,63})$");

    /**
     * @param code an action code
     * @return true when the code is well-formed: {@code <family>.<type>} (lower case, digits and {@code _}) or
     *         {@code custom:<name>}; a code outside {@link #ACTIONS} is well-formed too
     */
    public static boolean isActionCode(String code) {
        return code != null && ACTION_CODE.matcher(code).matches();
    }

    private IdentityAgentValues() {
    }

    /** Error codes of the agent routes ({@code LunixiApiException.code()}). */
    public static final class ErrorCode {

        /** 400: the verification request is invalid. */
        public static final String VERIFY_INVALID_INPUT = "identity.agent_verify.invalid_input";
        /** 400: a proof other than an HTTP message signature was sent. */
        public static final String VERIFY_PROOF_TYPE_UNSUPPORTED = "identity.agent_verify.proof_type_unsupported";
        /** 409: the idempotency key was already used with another request. */
        public static final String VERIFY_IDEMPOTENCY_CONFLICT = "identity.agent_verify.idempotency_conflict";
        /** 409: a request with the same idempotency key is still running. */
        public static final String VERIFY_IN_PROGRESS = "identity.agent_verify.in_progress";
        /** 503: verification is temporarily unavailable; retry. */
        public static final String VERIFY_VERIFICATION_UNAVAILABLE = "identity.agent_verify.verification_unavailable";
        /** Signing the evidence is temporarily unavailable. */
        public static final String VERIFY_SIGNING_UNAVAILABLE = "identity.agent_verify.signing_unavailable";
        /** The idempotency store is temporarily unavailable. */
        public static final String VERIFY_IDEMPOTENCY_UNAVAILABLE = "identity.agent_verify.idempotency_unavailable";
        /** The mandate debit outcome is unknown; retry with the same idempotency key. */
        public static final String VERIFY_CONSUMPTION_UNCERTAIN = "identity.agent_verify.consumption_uncertain";
        /** 503: your registered origins could not be read; retry. */
        public static final String VERIFY_MERCHANT_DOMAINS_UNAVAILABLE =
                "identity.agent_verify.merchant_domains_unavailable";
        /** 400: the mandate request is invalid. */
        public static final String MANDATE_INVALID_INPUT = "identity.agent_mandate.invalid_input";
        /** 404: the mandate does not exist or belongs to another merchant. */
        public static final String MANDATE_NOT_FOUND = "identity.agent_mandate.not_found";
        /** The mandate hold outcome is unknown; retry with the same idempotency key. */
        public static final String VERIFY_RESERVATION_UNCERTAIN = "identity.agent_verify.reservation_uncertain";
        /** 404: the reservation does not exist or belongs to another merchant. */
        public static final String RESERVATION_NOT_FOUND = "identity.agent_mandate.reservation_not_found";
        /** 409: the commit or release idempotency key was already used with another request. */
        public static final String MANDATE_IDEMPOTENCY_CONFLICT = "identity.agent_mandate.idempotency_conflict";
        /** 503: your agent policy could not be read; retry. */
        public static final String VERIFY_POLICY_UNAVAILABLE = "identity.agent_verify.policy_unavailable";
        /** 400: the user's confirmation did not verify; the reason is in {@code details.reason}. */
        public static final String MANDATE_CONFIRMATION_INVALID = "identity.agent_mandate.confirmation_invalid";
        /** 409: the reservation is not open (committed, released or expired); no challenge is issued. */
        public static final String RESERVATION_NOT_OPEN = "identity.agent_mandate.reservation_not_open";
        /** 400: the cursor of {@code agentMandates().list} / {@code listReservations} is invalid. */
        public static final String MANDATE_INVALID_CURSOR = "identity.agent_mandate.invalid_cursor";
        /** 400: the {@code status} filter of {@code agentMandates().list} / {@code listReservations} is invalid. */
        public static final String MANDATE_INVALID_STATUS_FILTER = "identity.agent_mandate.invalid_status_filter";
        /** 400: the cursor of {@code agentConfirmationKeys().list} is invalid. */
        public static final String CONFIRMATION_KEY_INVALID_CURSOR = "identity.agent_confirmation_key.invalid_cursor";
        /** 400: the {@code status} filter of {@code agentConfirmationKeys().list} is invalid. */
        public static final String CONFIRMATION_KEY_INVALID_STATUS_FILTER =
                "identity.agent_confirmation_key.invalid_status_filter";
        /** 400: the confirmation key request is invalid. */
        public static final String CONFIRMATION_KEY_INVALID_INPUT = "identity.agent_confirmation_key.invalid_input";
        /** 400: {@code rpId} is not one of your registered domains. */
        public static final String CONFIRMATION_KEY_RP_ID_NOT_REGISTERED =
                "identity.agent_confirmation_key.rp_id_not_registered";
        /** 409: this credential is already registered as an active key. */
        public static final String CONFIRMATION_KEY_ALREADY_REGISTERED =
                "identity.agent_confirmation_key.already_registered";
        /** 404: the confirmation key does not exist or belongs to another merchant. */
        public static final String CONFIRMATION_KEY_NOT_FOUND = "identity.agent_confirmation_key.not_found";
        /** 400: a filter of {@code agents().listVerifications} is invalid. */
        public static final String VERIFICATION_INVALID_FILTER = "identity.agent_verification.invalid_filter";
        /** 400: the cursor of {@code agents().listVerifications} is invalid. */
        public static final String VERIFICATION_INVALID_CURSOR = "identity.agent_verification.invalid_cursor";
        /** 404: the verification does not exist or belongs to another merchant. */
        public static final String VERIFICATION_NOT_FOUND = "identity.agent_verification.not_found";

        /** Every code, in the Node SDK's order. */
        public static final List<String> ALL = List.of(VERIFY_INVALID_INPUT, VERIFY_PROOF_TYPE_UNSUPPORTED,
                VERIFY_IDEMPOTENCY_CONFLICT, VERIFY_IN_PROGRESS, VERIFY_VERIFICATION_UNAVAILABLE,
                VERIFY_SIGNING_UNAVAILABLE, VERIFY_IDEMPOTENCY_UNAVAILABLE, VERIFY_CONSUMPTION_UNCERTAIN,
                VERIFY_MERCHANT_DOMAINS_UNAVAILABLE, VERIFY_RESERVATION_UNCERTAIN, VERIFY_POLICY_UNAVAILABLE,
                MANDATE_INVALID_INPUT, MANDATE_NOT_FOUND, MANDATE_IDEMPOTENCY_CONFLICT, MANDATE_CONFIRMATION_INVALID,
                MANDATE_INVALID_CURSOR, MANDATE_INVALID_STATUS_FILTER, RESERVATION_NOT_FOUND, RESERVATION_NOT_OPEN,
                CONFIRMATION_KEY_INVALID_INPUT, CONFIRMATION_KEY_ALREADY_REGISTERED,
                CONFIRMATION_KEY_RP_ID_NOT_REGISTERED, CONFIRMATION_KEY_NOT_FOUND, CONFIRMATION_KEY_INVALID_CURSOR,
                CONFIRMATION_KEY_INVALID_STATUS_FILTER, VERIFICATION_INVALID_FILTER, VERIFICATION_INVALID_CURSOR,
                VERIFICATION_NOT_FOUND);

        private ErrorCode() {
        }
    }
}
