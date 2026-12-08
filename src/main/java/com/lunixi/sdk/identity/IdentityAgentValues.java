package com.lunixi.sdk.identity;

import java.util.List;

/**
 * Value sets of the agent routes ({@code agents().verify}, {@code agentMandates()}), the Node SDK's
 * {@code IDENTITY_AGENT_*} lists and {@code IdentityAgentErrorCode}. Answers may carry values added later: keep values
 * you do not know.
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
            "currency_mismatch", "per_transaction_limit", "count_limit", "total_limit", "not_found");

    /** {@code mandateConsumption.skippedReason}: why the mandate was not debited. */
    public static final List<String> CONSUMPTION_SKIP_REASONS = List.of("consume_not_requested",
            "mandate_not_provided", "agent_not_verified", "subject_ref_missing", "replay_unprotected");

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
        /**
         * The mandate does not exist or belongs to another merchant (HTTP 200 {@code success: false},
         * {@code meta.statusCode} 404; raised with status 404).
         */
        public static final String MANDATE_NOT_FOUND = "identity.agent_mandate.not_found";

        /** Every code, in the Node SDK's order. */
        public static final List<String> ALL = List.of(VERIFY_INVALID_INPUT, VERIFY_PROOF_TYPE_UNSUPPORTED,
                VERIFY_IDEMPOTENCY_CONFLICT, VERIFY_IN_PROGRESS, VERIFY_VERIFICATION_UNAVAILABLE,
                VERIFY_SIGNING_UNAVAILABLE, VERIFY_IDEMPOTENCY_UNAVAILABLE, VERIFY_CONSUMPTION_UNCERTAIN,
                VERIFY_MERCHANT_DOMAINS_UNAVAILABLE, MANDATE_INVALID_INPUT, MANDATE_NOT_FOUND);

        private ErrorCode() {
        }
    }
}
