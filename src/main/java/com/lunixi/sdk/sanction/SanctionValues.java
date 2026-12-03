package com.lunixi.sdk.sanction;

import java.util.List;

/** Sanction screening wire values ({@code /api/v1/sanction}). The same sets as the Node and PHP SDKs. */
public final class SanctionValues {

    private SanctionValues() {
    }

    /** Risk domains a screening can be narrowed to ({@code riskDomains}). Omitted: every domain. */
    public static final class RiskDomain {
        public static final String SANCTIONS = "sanctions";
        public static final String PEP = "pep";
        public static final String RCA = "rca";
        public static final String WANTED = "wanted";
        public static final String REGULATORY = "regulatory";
        public static final String DEBARMENT = "debarment";
        public static final String OWNERSHIP = "ownership";
        public static final String VESSEL = "vessel";
        public static final String SECURITIES = "securities";
        public static final List<String> ALL = List.of(SANCTIONS, PEP, RCA, WANTED, REGULATORY, DEBARMENT,
                OWNERSHIP, VESSEL, SECURITIES);

        private RiskDomain() {
        }
    }

    /** Name-screening presets ({@code mode}). Sent with {@code riskDomains}, their intersection is screened. */
    public static final class ScreenMode {
        public static final String SANCTIONS_ONLY = "sanctions_only";
        public static final String SANCTIONS_PEP = "sanctions_pep";
        public static final String FULL_RISK = "full_risk";
        public static final List<String> ALL = List.of(SANCTIONS_ONLY, SANCTIONS_PEP, FULL_RISK);

        private ScreenMode() {
        }
    }

    /** Wallet-screening depth; the wider modes add exposure and crypto-intelligence hits. */
    public static final class WalletScreenMode {
        public static final String WALLET_SANCTIONS = "wallet_sanctions";
        public static final String WALLET_RISK = "wallet_risk";
        public static final String WALLET_FULL_AML = "wallet_full_aml";
        public static final List<String> ALL = List.of(WALLET_SANCTIONS, WALLET_RISK, WALLET_FULL_AML);

        private WalletScreenMode() {
        }
    }

    /** {@code subjectType}. */
    public static final class SubjectType {
        public static final String PERSON = "person";
        public static final String ORGANIZATION = "organization";
        public static final List<String> ALL = List.of(PERSON, ORGANIZATION);

        private SubjectType() {
        }
    }

    /**
     * How much of the requested scope a screening covered. {@code COMPLETE}: every requested risk domain was
     * screened. {@code PARTIAL}: some requested domain has no list ({@code uncoveredRiskDomains},
     * {@code uncoveredSources}); no match is clear only for what was screened. {@code DEGRADED}: the candidate search
     * was limited; run the screening again.
     */
    public static final class CoverageStatus {
        public static final String COMPLETE = "COMPLETE";
        public static final String PARTIAL = "PARTIAL";
        public static final String DEGRADED = "DEGRADED";
        public static final List<String> ALL = List.of(COMPLETE, PARTIAL, DEGRADED);

        private CoverageStatus() {
        }
    }

    /**
     * Bulk screening job states: {@code DRAFT → UPLOADED → VALIDATING → VALIDATED → QUEUED → RUNNING → REPORTING →
     * COMPLETED}, or {@code FAILED} ({@code failureCode}), {@code CANCELLED}, {@code ERASED}.
     */
    public static final class BatchStatus {
        public static final String DRAFT = "DRAFT";
        public static final String UPLOADED = "UPLOADED";
        public static final String VALIDATING = "VALIDATING";
        public static final String VALIDATED = "VALIDATED";
        public static final String QUEUED = "QUEUED";
        public static final String RUNNING = "RUNNING";
        public static final String REPORTING = "REPORTING";
        public static final String COMPLETED = "COMPLETED";
        public static final String FAILED = "FAILED";
        public static final String CANCELLED = "CANCELLED";
        public static final String ERASED = "ERASED";
        public static final List<String> ALL = List.of(DRAFT, UPLOADED, VALIDATING, VALIDATED, QUEUED, RUNNING,
                REPORTING, COMPLETED, FAILED, CANCELLED, ERASED);

        private BatchStatus() {
        }
    }

    /** Bulk screening report formats; {@code PDF} takes the language from {@code lang}, then Turkish. */
    public static final class BatchReportFormat {
        public static final String PDF = "pdf";
        public static final String PDF_TR = "pdf_tr";
        public static final String PDF_EN = "pdf_en";
        public static final String XLSX = "xlsx";
        public static final String CSV = "csv";
        public static final List<String> ALL = List.of(PDF, PDF_TR, PDF_EN, XLSX, CSV);

        private BatchReportFormat() {
        }
    }

    /** Bulk screening row and hit decisions ({@code decision} filter). */
    public static final class BatchDecision {
        public static final String BLOCK = "block";
        public static final String REVIEW = "review";
        public static final String ALLOW = "allow";
        public static final List<String> ALL = List.of(BLOCK, REVIEW, ALLOW);

        private BatchDecision() {
        }
    }

    /**
     * Why a screening's coverage is not {@code COMPLETE} ({@code coverageReasons}).
     * {@code JURISDICTION_LISTS_UNAVAILABLE} is informational: the country risk lists could not be read, so the
     * country was not assessed; the name result and {@code coverageStatus} are unchanged.
     */
    public static final class CoverageReason {
        public static final String NO_APPLICABLE_DOMAIN = "NO_APPLICABLE_DOMAIN";
        public static final String DOMAIN_NOT_PUBLISHED = "DOMAIN_NOT_PUBLISHED";
        public static final String DATASET_NOT_PUBLISHED = "DATASET_NOT_PUBLISHED";
        public static final String JURISDICTION_LISTS_UNAVAILABLE = "JURISDICTION_LISTS_UNAVAILABLE";
        public static final List<String> ALL = List.of(NO_APPLICABLE_DOMAIN, DOMAIN_NOT_PUBLISHED,
                DATASET_NOT_PUBLISHED, JURISDICTION_LISTS_UNAVAILABLE);

        private CoverageReason() {
        }
    }

    /**
     * Country risk lists of name screening ({@code jurisdictionRisk}). The subject's countries ({@code country},
     * {@code nationality}, {@code residenceCountry}, {@code registrationCountry}) are compared with each list one by
     * one. {@code FATF_CALL_FOR_ACTION} (effect {@code REVIEW}) turns an allow into a review;
     * {@code FATF_INCREASED_MONITORING} and {@code EU_HIGH_RISK_THIRD_COUNTRIES} (EU Delegated Regulation 2016/1675)
     * are information only ({@code INFO}). A country never blocks on its own.
     */
    public static final class JurisdictionListCode {
        public static final String FATF_CALL_FOR_ACTION = "FATF_CALL_FOR_ACTION";
        public static final String FATF_INCREASED_MONITORING = "FATF_INCREASED_MONITORING";
        public static final String EU_HIGH_RISK_THIRD_COUNTRIES = "EU_HIGH_RISK_THIRD_COUNTRIES";
        public static final List<String> ALL = List.of(FATF_CALL_FOR_ACTION, FATF_INCREASED_MONITORING,
                EU_HIGH_RISK_THIRD_COUNTRIES);

        private JurisdictionListCode() {
        }
    }

    /** Effect of a country risk match; {@code jurisdictionRisk.effect} is the strongest, {@code NONE} without one. */
    public static final class JurisdictionRiskEffect {
        public static final String REVIEW = "REVIEW";
        public static final String INFO = "INFO";
        public static final String NONE = "NONE";
        public static final List<String> ALL = List.of(REVIEW, INFO, NONE);

        private JurisdictionRiskEffect() {
        }
    }

    /**
     * {@code jurisdictionRisk.status}: {@code ASSESSED} (a country was compared), {@code NO_COUNTRY} (none was
     * given), {@code UNAVAILABLE} (the lists could not be read).
     */
    public static final class JurisdictionRiskStatus {
        public static final String ASSESSED = "ASSESSED";
        public static final String NO_COUNTRY = "NO_COUNTRY";
        public static final String UNAVAILABLE = "UNAVAILABLE";
        public static final List<String> ALL = List.of(ASSESSED, NO_COUNTRY, UNAVAILABLE);

        private JurisdictionRiskStatus() {
        }
    }

    /**
     * Why a website hit matched ({@code hits[].matchType}): the listed host itself ({@code EXACT_HOST}, score 100)
     * or a subdomain of it ({@code PARENT_DOMAIN}, score 80).
     */
    public static final class WebsiteMatchType {
        public static final String EXACT_HOST = "EXACT_HOST";
        public static final String PARENT_DOMAIN = "PARENT_DOMAIN";
        public static final List<String> ALL = List.of(EXACT_HOST, PARENT_DOMAIN);

        private WebsiteMatchType() {
        }
    }

    /** {@code hitType} of a match. */
    public static final class HitType {
        public static final String EXACT = "exact";
        public static final String PROBABLE = "probable";
        public static final String POSSIBLE = "possible";
        public static final List<String> ALL = List.of(EXACT, PROBABLE, POSSIBLE);

        private HitType() {
        }
    }
}
