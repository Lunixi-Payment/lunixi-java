package com.lunixi.sdk.fraud;

import java.util.Map;
import java.util.Objects;

/**
 * One entry of a decision's {@code warnings}: a request field that was missing ({@link #field()}) and the check family
 * that is weaker without it ({@link #affects()}). Informational only: a warning never changes the decision. Codes and
 * families are listed in {@link FraudDecisionWarningValues}; keep values you do not know.
 */
public final class FraudDecisionWarning {

    private final String code;
    private final String field;
    private final String affects;

    /**
     * @param code    the warning code, e.g. {@code field_missing}
     * @param field   the request field that was missing
     * @param affects the check family that is weaker without it
     */
    public FraudDecisionWarning(String code, String field, String affects) {
        this.code = code == null ? "" : code;
        this.field = field == null ? "" : field;
        this.affects = affects == null ? "" : affects;
    }

    static FraudDecisionWarning of(Map<?, ?> entry) {
        return new FraudDecisionWarning(text(entry.get("code")), text(entry.get("field")), text(entry.get("affects")));
    }

    private static String text(Object value) {
        return value instanceof String string ? string : "";
    }

    /** @return the warning code ({@link FraudDecisionWarningValues#CODES}), empty when absent */
    public String code() {
        return code;
    }

    /** @return the request field that was missing, e.g. {@code customer.id}; empty when absent */
    public String field() {
        return field;
    }

    /** @return the check family that is weaker ({@link FraudDecisionWarningValues#AFFECTS}), empty when absent */
    public String affects() {
        return affects;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof FraudDecisionWarning that && code.equals(that.code) && field.equals(that.field)
                && affects.equals(that.affects);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code, field, affects);
    }

    @Override
    public String toString() {
        return "FraudDecisionWarning{code=" + code + ", field=" + field + ", affects=" + affects + "}";
    }
}
