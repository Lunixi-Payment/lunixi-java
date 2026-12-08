package com.lunixi.sdk.fraud;

import java.util.List;

/**
 * {@code warnings} of a fraud decision ({@link FraudDecision#warnings()}).
 *
 * <p>Each warning names a request field that was missing and the check family that is weaker without it. Warnings are
 * informational: they never change the decision. New codes and families may be added; ignore unknown ones. The same
 * lists as the Node SDK's {@code decision-warning-values.js}.
 */
public final class FraudDecisionWarningValues {

    /** A request field that would strengthen a check was not sent. */
    public static final String FIELD_MISSING = "field_missing";

    /** Warning {@code code} values. */
    public static final List<String> CODES = List.of(FIELD_MISSING);

    /** Check families a warning can name ({@code affects}). */
    public static final List<String> AFFECTS = List.of(
            "customer_history", "amount_rules", "outcome_labels", "device_signals", "network_signals", "card_signals",
            "payee_history");

    private FraudDecisionWarningValues() {
    }
}
