package com.lunixi.sdk.identity;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Value sets of the agent routes ({@code agents()} with the agent sessions, {@code agentMandates()},
 * {@code agentConfirmationKeys()}), the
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

    /**
     * {@code agent.mandate.reason} and {@code mandateConsumption.outcome} (besides {@code allowed}).
     * {@code body_not_bound}: the mandate (or the action) requires that the agent's signature covers the request body
     * and it does not. {@code agent_operations_suspended}: your emergency stop is on. {@code issuer_inactive}: the
     * agent publisher of the mandate (or of an ancestor) is inactive for your account. {@code parent_not_active}: an
     * ancestor of a delegated mandate is no longer active. {@code amount_not_allowed}: a mandate that moves no money
     * was used with an amount.
     */
    public static final List<String> MANDATE_REASON_CODES = List.of("subject_mismatch", "revoked", "expired",
            "not_yet_valid", "exhausted", "agent_mismatch", "context_not_allowed", "recipient_not_allowed",
            "currency_mismatch", "per_transaction_limit", "count_limit", "total_limit", "not_found",
            "action_not_allowed", "tool_not_allowed", "audience_mismatch", "amount_missing", "data_scope_not_allowed",
            "instrument_not_allowed", "institution_not_allowed", "action_per_transaction_limit", "action_count_limit",
            "action_total_limit", "velocity_amount_limit", "velocity_count_limit", "confirmation_required",
            "body_not_bound", "agent_operations_suspended", "issuer_inactive", "parent_not_active",
            "amount_not_allowed");

    /**
     * {@code mandateConsumption.skippedReason} and {@code mandateReservation.skippedReason}: why the mandate was not
     * debited or held. {@code session_not_active} / {@code session_binding_mismatch} come with a
     * {@code sessionToken}; {@code session_limit} / {@code catalog_version_unsupported} are also the {@code reason} of
     * a session that was not opened.
     */
    public static final List<String> CONSUMPTION_SKIP_REASONS = List.of("consume_not_requested",
            "mandate_not_provided", "agent_not_verified", "subject_ref_missing", "replay_unprotected",
            "session_not_active", "session_binding_mismatch", "session_limit", "catalog_version_unsupported",
            "agent_operations_suspended");

    /**
     * {@code outcome} of {@code agents().commitReservation} / {@code releaseReservation}. With
     * {@code confirmation_required} (no confirmation sent) and {@code confirmation_invalid} (the assertion did not
     * verify; the reason is in {@code confirmationReason}) the hold stays open. {@code confirmed} is the outcome of
     * {@code agents().confirmReservation}: the assertion is recorded and the hold stays {@code reserved}.
     * {@code currency_mismatch}, {@code action_mismatch}, {@code recipient_mismatch} and {@code agent_key_mismatch}:
     * a binding field sent with the commit differs from the hold; the hold stays open.
     * {@code agent_operations_suspended}, {@code issuer_inactive} and {@code parent_not_active}: no commit or
     * confirmation happens and the hold stays open (releasing it still works).
     */
    public static final List<String> RESERVATION_OUTCOMES = List.of("committed", "released", "reservation_expired",
            "reservation_committed", "reservation_released", "amount_mismatch", "arguments_mismatch",
            "confirmation_required", "confirmation_invalid", "confirmed", "currency_mismatch", "action_mismatch",
            "recipient_mismatch", "agent_key_mismatch", "agent_operations_suspended", "issuer_inactive",
            "parent_not_active");

    /**
     * {@code releaseReason} of a released hold; {@code mandate_revoked}: the mandate (or an ancestor) was revoked.
     */
    public static final List<String> RESERVATION_RELEASE_REASONS = List.of("requested", "expired", "subject_erased",
            "mandate_revoked");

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
            "agent_proof_missing", "mandate_not_provided", "mandate_refused", "confirmation_required",
            "session_not_active", "session_binding_mismatch", "body_not_bound", "agent_operations_suspended");

    /**
     * Stored status of an agent session (the {@code status} filter of {@code agentMandates().listSessions}). An
     * active session past its expiry or idle timeout reads {@code expired}.
     */
    public static final List<String> SESSION_STATUSES = List.of("active", "ended", "expired");

    /**
     * {@code session.status} of {@code agents().introspectSession} and of {@code agents().verify} with a
     * {@code sessionToken}: a stored status or {@code not_found} (an unknown token and another merchant's token get
     * the same answer).
     */
    public static final List<String> SESSION_LOOKUP_STATUSES = List.of("active", "ended", "expired", "not_found");

    /** {@code endReason} of a session. */
    public static final List<String> SESSION_END_REASONS = List.of("logout", "mandate_revoked", "subject_erased",
            "expired", "idle_timeout", "ended_by_merchant");

    /** {@code endReason} you can send to {@code agents().endSession} (the others are written by Lunixi). */
    public static final List<String> SESSION_REQUESTED_END_REASONS = List.of("logout", "ended_by_merchant");

    /**
     * {@code session.binding}: whether the agent that signed the call opened the session. Present only when the call
     * carried an agent proof and the session was found.
     */
    public static final List<String> SESSION_BINDINGS = List.of("matched", "issuer_mismatch", "key_mismatch",
            "proof_failed", "proof_missing");

    /**
     * {@code include} of {@code agents().verify}: {@code trust} (the trust layers named separately) and
     * {@code agentHistory} (facts about the publisher at your account).
     */
    public static final List<String> VERIFY_INCLUDE_VALUES = List.of("trust", "agentHistory");

    /**
     * {@code trust.publisher} of {@code agents().verify}: {@code verified} means the publisher's signature checked
     * out, not that the agent is trustworthy.
     */
    public static final List<String> TRUST_PUBLISHER_STATES = List.of("verified", "unverified", "failed");

    /** {@code selector} of the answer of {@code agentMandates().revokeAll}. */
    public static final List<String> REVOKE_ALL_SELECTORS = List.of("subject", "issuer");

    /**
     * Known {@code details.reason} values of 400 {@link ErrorCode#MANDATE_DELEGATION_REFUSED}
     * ({@code details.field} names the body field). A failed {@code agentProof} carries the verification reason
     * instead, so the list is not closed.
     */
    public static final List<String> DELEGATION_REFUSAL_REASONS = List.of("not_subset", "exceeds_parent",
            "looser_than_parent", "currency_mismatch", "before_parent", "after_parent", "differs_from_parent",
            "not_allowed", "exceeds_max_depth", "same_issuer", "subject_mismatch", "parent_not_active",
            "agent_operations_suspended", "issuer_inactive", "issuer_not_registered", "issuer_mismatch",
            "not_supported");

    /** {@code trust.session.status} of {@code agents().verify} ({@code not_presented}: no session token sent). */
    public static final List<String> TRUST_SESSION_STATUSES = List.of("active", "ended", "expired", "not_found",
            "not_presented", "not_opened");

    /**
     * {@code details.reason} of 400 {@link ErrorCode#ENDPOINT_DOMAIN_INVALID_INPUT}; the SDK refuses the same domains
     * before sending.
     */
    public static final List<String> ENDPOINT_DOMAIN_REJECTIONS = List.of("required", "too_long",
            "scheme_not_allowed", "path_not_allowed", "wildcard_not_allowed", "userinfo_not_allowed",
            "whitespace_not_allowed", "ip_literal_not_allowed", "invalid_port", "invalid_hostname");

    /** {@code status} of a shared publisher directory entry. */
    public static final List<String> PUBLISHER_DIRECTORY_STATUSES = List.of("listed", "suspended");

    /** The most mandates one {@code agentMandates().revokeAll} call handles; repeat while {@code hasMore}. */
    public static final int REVOKE_ALL_BATCH_LIMIT = 500;

    /** The shallowest {@code delegation.maxDepth} (the root mandate is depth 0). */
    public static final int DELEGATION_MIN_DEPTH = 1;

    /** The deepest delegation chain ({@code delegation.maxDepth} 1-3; the root mandate is depth 0). */
    public static final int DELEGATION_MAX_DEPTH = 3;

    /** The most agent endpoint domains per account. */
    public static final int ENDPOINT_DOMAIN_MAX = 50;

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

    /**
     * Version of the action catalog below ({@code actionCatalogVersion} of a mandate). Version 2 added the
     * {@code auth} family and the {@code access} nature; a mandate created before version 2 cannot open agent
     * sessions ({@code catalog_version_unsupported}).
     */
    public static final int ACTION_CATALOG_VERSION = 2;

    /** Product families of the action catalog: the part of an action code before the dot. */
    public static final List<String> ACTION_FAMILIES = List.of("account", "transfer", "payee", "card", "payment",
            "wallet", "loan", "investment", "insurance", "open_banking", "commercial", "profile", "support", "auth");

    /**
     * Action codes of catalog version 2 ({@code <family>.<type>}), for {@code action} of {@code agents().verify} and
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
            "support.ticket_create", "support.dispute_create", "support.document_request",
            "auth.login", "auth.token_refresh", "auth.logout", "auth.signup", "auth.password_reset",
            "auth.session_list");

    /** {@code actions[].attributes.nature} of an action outside the catalog. */
    public static final List<String> ACTION_NATURES = List.of("money_movement", "commitment", "setting_change",
            "data_read", "access");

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
        /**
         * 404: the reservation has no transaction receipt (not committed, or committed before receipts existed);
         * {@code agents().getReservationReceipt}.
         */
        public static final String RECEIPT_NOT_FOUND = "identity.agent_mandate.receipt_not_found";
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
        /** 400: the agent session request is invalid. */
        public static final String SESSION_INVALID_INPUT = "identity.agent_session.invalid_input";
        /** 400: the agent session request body could not be read. */
        public static final String SESSION_INVALID_PAYLOAD = "identity.agent_session.invalid_payload";
        /** 400: the session token is malformed (the token is never echoed). */
        public static final String SESSION_INVALID_TOKEN = "identity.agent_session.invalid_token";
        /** 404: the agent session does not exist or belongs to another merchant. */
        public static final String SESSION_NOT_FOUND = "identity.agent_session.not_found";
        /** 503: agent sessions are temporarily unavailable; retry. */
        public static final String SESSION_UNAVAILABLE = "identity.agent_session.unavailable";
        /** 400: the cursor of {@code agentMandates().listSessions} is invalid. */
        public static final String SESSION_INVALID_CURSOR = "identity.agent_session.invalid_cursor";
        /** 400: the {@code status} filter of {@code agentMandates().listSessions} is invalid. */
        public static final String SESSION_INVALID_STATUS_FILTER = "identity.agent_session.invalid_status_filter";
        /** 400: the delegated mandate breaks a delegation rule ({@code details.field}, {@code details.reason}). */
        public static final String MANDATE_DELEGATION_REFUSED = "identity.agent_mandate.delegation_refused";
        /** 400: the emergency stop request is invalid ({@code reason} is required when turning it on). */
        public static final String POLICY_INVALID_INPUT = "identity.agent_policy.invalid_input";
        /** 400: the issuer or key id of {@code agents().getIssuerHistory} is invalid. */
        public static final String HISTORY_INVALID_INPUT = "identity.agent_history.invalid_input";
        /** 404: the agent publisher is not registered for your account. */
        public static final String HISTORY_ISSUER_NOT_FOUND = "identity.agent_history.issuer_not_found";
        /** 400: a publisher registry request (issuer id, directory id) is invalid. */
        public static final String REGISTRY_INVALID_INPUT = "identity.agent_registry.invalid_input";
        /** 400: the agent endpoint domain is invalid ({@code details.reason}). */
        public static final String ENDPOINT_DOMAIN_INVALID_INPUT = "identity.agent_endpoint_domain.invalid_input";
        /** 409: the account already has the most agent endpoint domains (50). */
        public static final String ENDPOINT_DOMAIN_LIMIT_REACHED = "identity.agent_endpoint_domain.limit_reached";
        /** 404: the agent endpoint domain does not exist or belongs to another merchant. */
        public static final String ENDPOINT_DOMAIN_NOT_FOUND = "identity.agent_endpoint_domain.not_found";
        /** 400: the publisher directory id is invalid. */
        public static final String PUBLISHER_DIRECTORY_INVALID_INPUT =
                "identity.agent_publisher_directory.invalid_input";
        /** 404: the publisher directory entry does not exist. */
        public static final String PUBLISHER_DIRECTORY_NOT_FOUND = "identity.agent_publisher_directory.not_found";
        /** 404: the publisher directory entry is not enabled for your account. */
        public static final String PUBLISHER_DIRECTORY_NOT_ENABLED = "identity.agent_publisher_directory.not_enabled";
        /** 409: the publisher directory entry is suspended. */
        public static final String PUBLISHER_DIRECTORY_ENTRY_SUSPENDED =
                "identity.agent_publisher_directory.entry_suspended";
        /** 409: the same publisher is registered by hand for your account. */
        public static final String PUBLISHER_DIRECTORY_ISSUER_CONFLICT =
                "identity.agent_publisher_directory.issuer_conflict";

        /** Every code, in the Node SDK's order. */
        public static final List<String> ALL = List.of(VERIFY_INVALID_INPUT, VERIFY_PROOF_TYPE_UNSUPPORTED,
                VERIFY_IDEMPOTENCY_CONFLICT, VERIFY_IN_PROGRESS, VERIFY_VERIFICATION_UNAVAILABLE,
                VERIFY_SIGNING_UNAVAILABLE, VERIFY_IDEMPOTENCY_UNAVAILABLE, VERIFY_CONSUMPTION_UNCERTAIN,
                VERIFY_MERCHANT_DOMAINS_UNAVAILABLE, VERIFY_RESERVATION_UNCERTAIN, VERIFY_POLICY_UNAVAILABLE,
                MANDATE_INVALID_INPUT, MANDATE_NOT_FOUND, MANDATE_IDEMPOTENCY_CONFLICT, MANDATE_CONFIRMATION_INVALID,
                MANDATE_INVALID_CURSOR, MANDATE_INVALID_STATUS_FILTER, RESERVATION_NOT_FOUND, RESERVATION_NOT_OPEN,
                RECEIPT_NOT_FOUND, CONFIRMATION_KEY_INVALID_INPUT, CONFIRMATION_KEY_ALREADY_REGISTERED,
                CONFIRMATION_KEY_RP_ID_NOT_REGISTERED, CONFIRMATION_KEY_NOT_FOUND, CONFIRMATION_KEY_INVALID_CURSOR,
                CONFIRMATION_KEY_INVALID_STATUS_FILTER, VERIFICATION_INVALID_FILTER, VERIFICATION_INVALID_CURSOR,
                VERIFICATION_NOT_FOUND, SESSION_INVALID_INPUT, SESSION_INVALID_PAYLOAD, SESSION_INVALID_TOKEN,
                SESSION_NOT_FOUND, SESSION_UNAVAILABLE, SESSION_INVALID_CURSOR, SESSION_INVALID_STATUS_FILTER,
                MANDATE_DELEGATION_REFUSED, POLICY_INVALID_INPUT, HISTORY_INVALID_INPUT, HISTORY_ISSUER_NOT_FOUND,
                REGISTRY_INVALID_INPUT, ENDPOINT_DOMAIN_INVALID_INPUT, ENDPOINT_DOMAIN_LIMIT_REACHED, ENDPOINT_DOMAIN_NOT_FOUND,
                PUBLISHER_DIRECTORY_INVALID_INPUT, PUBLISHER_DIRECTORY_NOT_FOUND, PUBLISHER_DIRECTORY_NOT_ENABLED,
                PUBLISHER_DIRECTORY_ENTRY_SUSPENDED, PUBLISHER_DIRECTORY_ISSUER_CONFLICT);

        private ErrorCode() {
        }
    }
}
