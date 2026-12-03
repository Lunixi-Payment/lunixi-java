package com.lunixi.sdk.wallet;

import java.util.List;

/** Wallet wire values ({@code /api/v1/wallet}). The same sets as the Node and PHP SDKs. */
public final class WalletValues {

    private WalletValues() {
    }

    /** {@code accountType} of an end user. */
    public static final class AccountType {
        public static final String PERSONAL = "PERSONAL";
        public static final String BUSINESS = "BUSINESS";
        public static final List<String> ALL = List.of(PERSONAL, BUSINESS);

        private AccountType() {
        }
    }

    /** {@code status} of an end user. */
    public static final class EndUserStatus {
        public static final String ACTIVE = "ACTIVE";
        public static final String FROZEN = "FROZEN";
        public static final String CLOSED = "CLOSED";
        public static final List<String> ALL = List.of(ACTIVE, FROZEN, CLOSED);

        private EndUserStatus() {
        }
    }

    /** {@code kycLevel} of an end user. */
    public static final class KycLevel {
        public static final String NONE = "NONE";
        public static final String LOW = "LOW";
        public static final String SUBSTANTIAL = "SUBSTANTIAL";
        public static final String HIGH = "HIGH";
        public static final List<String> ALL = List.of(NONE, LOW, SUBSTANTIAL, HIGH);

        private KycLevel() {
        }
    }

    /** {@code otpChannel} of a two-step money movement. */
    public static final class OtpChannel {
        public static final String EMAIL = "EMAIL";
        public static final String SMS = "SMS";
        public static final String PUSH = "PUSH";
        public static final List<String> ALL = List.of(EMAIL, SMS, PUSH);

        private OtpChannel() {
        }
    }

    /** {@code qrType}. Static codes carry no amount; dynamic ones require it. */
    public static final class QrType {
        public static final String P2P_STATIC = "P2P_STATIC";
        public static final String P2P_DYNAMIC = "P2P_DYNAMIC";
        public static final String MERCHANT_STATIC = "MERCHANT_STATIC";
        public static final String MERCHANT_DYNAMIC = "MERCHANT_DYNAMIC";
        public static final List<String> ALL = List.of(P2P_STATIC, P2P_DYNAMIC, MERCHANT_STATIC, MERCHANT_DYNAMIC);

        private QrType() {
        }
    }

    /** {@code format} of {@link WalletQr#image}. */
    public static final class QrImageFormat {
        public static final String SVG = "svg";
        public static final String PNG = "png";
        public static final List<String> ALL = List.of(SVG, PNG);

        private QrImageFormat() {
        }
    }

    /** {@code targetType} of a bulk payout item. */
    public static final class BulkTargetType {
        public static final String WALLET = "WALLET";
        public static final String IBAN = "IBAN";
        public static final List<String> ALL = List.of(WALLET, IBAN);

        private BulkTargetType() {
        }
    }

    /** {@code status} of a corporate account. */
    public static final class CorporateAccountStatus {
        public static final String ACTIVE = "ACTIVE";
        public static final String ARCHIVED = "ARCHIVED";
        public static final List<String> ALL = List.of(ACTIVE, ARCHIVED);

        private CorporateAccountStatus() {
        }
    }

    /** {@code reason} of a customer session revoke. */
    public static final class CustomerSessionRevokeReason {
        public static final String USER_DELETED = "USER_DELETED";
        public static final String WALLET_DETACHED = "WALLET_DETACHED";
        public static final String CREDENTIALS_CHANGED = "CREDENTIALS_CHANGED";
        public static final List<String> ALL = List.of(USER_DELETED, WALLET_DETACHED, CREDENTIALS_CHANGED);

        private CustomerSessionRevokeReason() {
        }
    }

    /** Where the session code was sent (information only; the merchant does not choose it). */
    public static final class CustomerSessionDeliveryChannel {
        public static final String EMAIL = "EMAIL";
        public static final String SMS = "SMS";
        public static final List<String> ALL = List.of(EMAIL, SMS);

        private CustomerSessionDeliveryChannel() {
        }
    }

    /** {@code MERCHANT_LOGIN} = first activation; {@code LOGIN} / {@code DEVICE_VERIFY} = an active customer signing in again. */
    public static final class CustomerSessionOtpPurpose {
        public static final String MERCHANT_LOGIN = "MERCHANT_LOGIN";
        public static final String LOGIN = "LOGIN";
        public static final String DEVICE_VERIFY = "DEVICE_VERIFY";
        public static final List<String> ALL = List.of(MERCHANT_LOGIN, LOGIN, DEVICE_VERIFY);

        private CustomerSessionOtpPurpose() {
        }
    }

    /** {@code enrollment.status} of a create-end-user answer that carried {@code customerContact}. */
    public static final class CustomerEnrollmentStatus {
        public static final String CREATED = "CREATED";
        public static final String ALREADY_ENROLLED = "ALREADY_ENROLLED";
        public static final String LINKED_EXISTING = "LINKED_EXISTING";
        public static final List<String> ALL = List.of(CREATED, ALREADY_ENROLLED, LINKED_EXISTING);

        private CustomerEnrollmentStatus() {
        }
    }

    /** Status of the customer's wallet identity. */
    public static final class CustomerIdentityStatus {
        public static final String PENDING_ACTIVATION = "PENDING_ACTIVATION";
        public static final String ACTIVE = "ACTIVE";
        public static final List<String> ALL = List.of(PENDING_ACTIVATION, ACTIVE);

        private CustomerIdentityStatus() {
        }
    }

    /** Whether the end user was attached to the wallet identity now or before. */
    public static final class CustomerAttachStatus {
        public static final String ATTACHED = "ATTACHED";
        public static final String ALREADY_ATTACHED = "ALREADY_ATTACHED";
        public static final List<String> ALL = List.of(ATTACHED, ALREADY_ATTACHED);

        private CustomerAttachStatus() {
        }
    }

    /**
     * Error codes of the customer session routes and of the portal calls made with its tokens: only the codes the
     * gateway really returns. A missing key permission is always 403 {@code auth.permission.forbidden} on these routes
     * (body {@code required}, {@code missing}), never {@code WALLET_INSUFFICIENT_SCOPE}. {@code AUTH_UPSTREAM_ERROR}
     * (502) is returned by the customer session routes only.
     */
    public static final class CustomerSessionErrorCode {
        public static final String PERMISSION_FORBIDDEN = "auth.permission.forbidden";
        public static final String RATE_LIMIT_EXCEEDED = "RATE_LIMIT_EXCEEDED";
        public static final String NOT_FOUND = "WALLET_NOT_FOUND";
        public static final String CONTACT_PINNED = "WALLET_CUSTOMER_CONTACT_PINNED";
        public static final String CONTACT_CONFLICT = "WALLET_CUSTOMER_CONTACT_CONFLICT";
        public static final String ENDUSER_ATTACH_MISMATCH = "WALLET_ENDUSER_ATTACH_MISMATCH";
        public static final String ATTACH_UNCONFIRMED = "WALLET_CUSTOMER_ATTACH_UNCONFIRMED";
        public static final String NOT_ENROLLED = "WALLET_CUSTOMER_NOT_ENROLLED";
        public static final String STATE_INVALID = "WALLET_STATE_INVALID";
        public static final String STORE_NAME_UNAVAILABLE = "WALLET_STORE_NAME_UNAVAILABLE";
        public static final String SESSION_NOT_ISSUED = "WALLET_CUSTOMER_SESSION_NOT_ISSUED";
        public static final String REVOKE_INCOMPLETE = "WALLET_CUSTOMER_REVOKE_INCOMPLETE";
        public static final String SESSION_BINDING_MISMATCH = "AUTH_SESSION_BINDING_MISMATCH";
        public static final String SESSION_BINDING_REQUIRED = "AUTH_SESSION_BINDING_REQUIRED";
        public static final String REFRESH_REUSED = "AUTH_REFRESH_REUSED";
        public static final String REFRESH_INVALID = "AUTH_REFRESH_INVALID";
        public static final String REFRESH_IN_PROGRESS = "AUTH_REFRESH_IN_PROGRESS";
        public static final String SESSION_EXPIRED = "AUTH_SESSION_EXPIRED";
        public static final String CUSTOMER_SESSION_INVALID = "AUTH_CUSTOMER_SESSION_INVALID";
        public static final String CUSTOMER_REAUTH_REQUIRED = "AUTH_CUSTOMER_REAUTH_REQUIRED";
        public static final String DEVICE_REVERIFY_REQUIRED = "AUTH_DEVICE_REVERIFY_REQUIRED";
        public static final String MERCHANT_SESSION_INPUT_INVALID = "AUTH_MERCHANT_SESSION_INPUT_INVALID";
        public static final String MERCHANT_SESSION_UNAVAILABLE = "AUTH_MERCHANT_SESSION_UNAVAILABLE";
        public static final String MERCHANT_SESSION_RATE_LIMITED = "AUTH_MERCHANT_SESSION_RATE_LIMITED";
        public static final String MERCHANT_SESSION_PASSWORD_NOT_EXPECTED = "AUTH_MERCHANT_SESSION_PASSWORD_NOT_EXPECTED";
        public static final String MERCHANT_REVOKE_REASON_INVALID = "AUTH_MERCHANT_REVOKE_REASON_INVALID";
        public static final String CUSTOMER_PHONE_INVALID = "AUTH_CUSTOMER_PHONE_INVALID";
        public static final String CUSTOMER_EMAIL_REQUIRED = "AUTH_CUSTOMER_EMAIL_REQUIRED";
        public static final String CUSTOMER_PASSWORD_REQUIRED = "AUTH_CUSTOMER_PASSWORD_REQUIRED";
        public static final String CUSTOMER_PASSWORD_EXPIRED = "AUTH_CUSTOMER_PASSWORD_EXPIRED";
        public static final String CUSTOMER_OTP_DESTINATION_NOT_VERIFIED = "AUTH_CUSTOMER_OTP_DESTINATION_NOT_VERIFIED";
        public static final String INVALID_CREDENTIALS = "AUTH_INVALID_CREDENTIALS";
        public static final String CREDENTIAL_BINDING_MISMATCH = "AUTH_CREDENTIAL_BINDING_MISMATCH";
        public static final String ACCOUNT_NOT_ACTIVE = "AUTH_ACCOUNT_NOT_ACTIVE";
        public static final String ACCOUNT_LOCKED = "AUTH_ACCOUNT_LOCKED";
        public static final String CONTACT_SYNC_PENDING = "AUTH_CONTACT_SYNC_PENDING";
        public static final String OTP_INVALID = "AUTH_OTP_INVALID";
        public static final String OTP_INVALID_INPUT = "AUTH_OTP_INVALID_INPUT";
        public static final String OTP_VERIFY_FAILED = "AUTH_OTP_VERIFY_FAILED";
        public static final String OTP_EXPIRED = "AUTH_OTP_EXPIRED";
        public static final String OTP_NOT_PENDING = "AUTH_OTP_NOT_PENDING";
        public static final String OTP_FRESH_START_REQUIRED = "AUTH_OTP_FRESH_START_REQUIRED";
        public static final String OTP_RESEND_THROTTLED = "AUTH_OTP_RESEND_THROTTLED";
        public static final String OTP_ACCOUNT_LOCKED = "AUTH_OTP_ACCOUNT_LOCKED";
        public static final String OTP_ACCOUNT_UNAVAILABLE = "AUTH_OTP_ACCOUNT_UNAVAILABLE";
        public static final String OTP_DEVICE_UNAVAILABLE = "AUTH_OTP_DEVICE_UNAVAILABLE";
        public static final String OTP_CHANNEL_UNAVAILABLE = "AUTH_OTP_CHANNEL_UNAVAILABLE";
        public static final String SERVICE_UNAVAILABLE = "AUTH_SERVICE_UNAVAILABLE";
        public static final String INTERNAL_ERROR = "AUTH_INTERNAL_ERROR";
        public static final String UPSTREAM_ERROR = "AUTH_UPSTREAM_ERROR";
        public static final String CONTACT_CHANGE_IN_PROGRESS = "AUTH_CONTACT_CHANGE_IN_PROGRESS";
        public static final String CUSTOMER_IDENTITY_NOT_FOUND = "AUTH_CUSTOMER_IDENTITY_NOT_FOUND";
        public static final String PHONE_VERIFICATION_BINDING_INVALID = "AUTH_CUSTOMER_PHONE_VERIFICATION_BINDING_INVALID";
        public static final String PHONE_VERIFICATION_REJECTED = "AUTH_CUSTOMER_PHONE_VERIFICATION_REJECTED";
        public static final String PHONE_VERIFICATION_UNAVAILABLE = "AUTH_CUSTOMER_PHONE_VERIFICATION_UNAVAILABLE";
        /** Every code above, in table order. */
        public static final List<String> ALL = List.of(
                PERMISSION_FORBIDDEN,
                RATE_LIMIT_EXCEEDED,
                NOT_FOUND,
                CONTACT_PINNED,
                CONTACT_CONFLICT,
                ENDUSER_ATTACH_MISMATCH,
                ATTACH_UNCONFIRMED,
                NOT_ENROLLED,
                STATE_INVALID,
                STORE_NAME_UNAVAILABLE,
                SESSION_NOT_ISSUED,
                REVOKE_INCOMPLETE,
                SESSION_BINDING_MISMATCH,
                SESSION_BINDING_REQUIRED,
                REFRESH_REUSED,
                REFRESH_INVALID,
                REFRESH_IN_PROGRESS,
                SESSION_EXPIRED,
                CUSTOMER_SESSION_INVALID,
                CUSTOMER_REAUTH_REQUIRED,
                DEVICE_REVERIFY_REQUIRED,
                MERCHANT_SESSION_INPUT_INVALID,
                MERCHANT_SESSION_UNAVAILABLE,
                MERCHANT_SESSION_RATE_LIMITED,
                MERCHANT_SESSION_PASSWORD_NOT_EXPECTED,
                MERCHANT_REVOKE_REASON_INVALID,
                CUSTOMER_PHONE_INVALID,
                CUSTOMER_EMAIL_REQUIRED,
                CUSTOMER_PASSWORD_REQUIRED,
                CUSTOMER_PASSWORD_EXPIRED,
                CUSTOMER_OTP_DESTINATION_NOT_VERIFIED,
                INVALID_CREDENTIALS,
                CREDENTIAL_BINDING_MISMATCH,
                ACCOUNT_NOT_ACTIVE,
                ACCOUNT_LOCKED,
                CONTACT_SYNC_PENDING,
                OTP_INVALID,
                OTP_INVALID_INPUT,
                OTP_VERIFY_FAILED,
                OTP_EXPIRED,
                OTP_NOT_PENDING,
                OTP_FRESH_START_REQUIRED,
                OTP_RESEND_THROTTLED,
                OTP_ACCOUNT_LOCKED,
                OTP_ACCOUNT_UNAVAILABLE,
                OTP_DEVICE_UNAVAILABLE,
                OTP_CHANNEL_UNAVAILABLE,
                SERVICE_UNAVAILABLE,
                INTERNAL_ERROR,
                UPSTREAM_ERROR,
                CONTACT_CHANGE_IN_PROGRESS,
                CUSTOMER_IDENTITY_NOT_FOUND,
                PHONE_VERIFICATION_BINDING_INVALID,
                PHONE_VERIFICATION_REJECTED,
                PHONE_VERIFICATION_UNAVAILABLE);

        private CustomerSessionErrorCode() {
        }
    }

    /**
     * {@code 422} password policy refusals of {@code complete} ({@code newPassword}). The code is not consumed: ask for
     * another password and complete again with the same code.
     */
    public static final List<String> CUSTOMER_PASSWORD_POLICY_CODES = List.of(
            "AUTH_CUSTOMER_PASSWORD_TOO_SHORT",
            "AUTH_CUSTOMER_PASSWORD_TOO_LONG",
            "AUTH_CUSTOMER_PASSWORD_SEQUENTIAL",
            "AUTH_CUSTOMER_PASSWORD_REPEATED",
            "AUTH_CUSTOMER_PASSWORD_DATE_PATTERN",
            "AUTH_CUSTOMER_PASSWORD_CONTAINS_PHONE",
            "AUTH_CUSTOMER_PASSWORD_TOO_COMMON",
            "AUTH_CUSTOMER_PASSWORD_INVALID",
            "AUTH_CUSTOMER_PASSWORD_REUSED");

    /** {@code customerContact} of {@code createEndUser}: the code address, pinned for good. */
    public static final List<String> CUSTOMER_CONTACT_FIELDS = List.of("email");
    /** The longest {@code customerContact.email}. */
    public static final int CUSTOMER_CONTACT_EMAIL_MAX = 160;
}
