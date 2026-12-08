package com.lunixi.sdk.identity;

import java.util.ArrayList;
import java.util.List;

/**
 * One allowed action of a mandate ({@code actions[]} of {@code agentMandates.create}). When a mandate lists actions,
 * only those actions are covered.
 *
 * <pre>
 * IdentityAgentMandateAction.create("transfer.fast")
 *         .perTransactionMax("25000").totalMax("100000").maxCount(20)
 *         .recipientRefs(List.of("payee-001"))
 *         .requiresConfirmation(true);
 * IdentityAgentMandateAction.create("account.transactions_read")
 *         .accountRefs(List.of("account-001")).lookbackDays(90);
 * IdentityAgentMandateAction.create("custom:gift_card_order")
 *         .nature("money_movement").limitForms(List.of("amount", "count")).risk("medium").reversible(false);
 * </pre>
 *
 * <p>Attributes ({@link #nature}, {@link #limitForms}, {@link #risk}, {@link #reversible}) are accepted only for an
 * action outside the catalog ({@link IdentityAgentValues#ACTIONS}); without them the most cautious defaults apply.
 * Amount limits are positive canonical minor-unit strings in the mandate currency. References are stored only as keyed
 * hashes. {@link #toString()} prints no values.
 */
public final class IdentityAgentMandateAction {

    final String code;
    String nature;
    List<String> limitForms;
    String risk;
    Boolean reversible;
    String perTransactionMax;
    String totalMax;
    Integer maxCount;
    List<String> accountRefs;
    Integer lookbackDays;
    List<String> recipientRefs;
    List<String> instrumentRefs;
    List<String> institutionRefs;
    Boolean requiresConfirmation;
    Boolean requireBodyBound;

    private IdentityAgentMandateAction(String code) {
        this.code = code;
    }

    /**
     * @param code an action code {@code <family>.<type>} ({@link IdentityAgentValues#ACTIONS}) or
     *             {@code custom:<name>}
     * @return an action without limits
     */
    public static IdentityAgentMandateAction create(String code) {
        return new IdentityAgentMandateAction(code);
    }

    /**
     * @param nature {@code attributes.nature}, one of {@link IdentityAgentValues#ACTION_NATURES}
     * @return this action
     */
    public IdentityAgentMandateAction nature(String nature) {
        this.nature = nature;
        return this;
    }

    /**
     * @param limitForms {@code attributes.limitForms}, 1-4 of {@link IdentityAgentValues#ACTION_LIMIT_FORMS}
     * @return this action
     */
    public IdentityAgentMandateAction limitForms(List<String> limitForms) {
        this.limitForms = copy(limitForms);
        return this;
    }

    /**
     * @param risk {@code attributes.risk}, one of {@link IdentityAgentValues#ACTION_RISKS}
     * @return this action
     */
    public IdentityAgentMandateAction risk(String risk) {
        this.risk = risk;
        return this;
    }

    /**
     * @param reversible {@code attributes.reversible}: whether the user can undo the action
     * @return this action
     */
    public IdentityAgentMandateAction reversible(boolean reversible) {
        this.reversible = reversible;
        return this;
    }

    /**
     * @param perTransactionMax {@code limits.perTransactionMax}: a positive canonical minor-unit string
     * @return this action
     */
    public IdentityAgentMandateAction perTransactionMax(String perTransactionMax) {
        this.perTransactionMax = perTransactionMax;
        return this;
    }

    /**
     * @param totalMax {@code limits.totalMax}: a positive canonical minor-unit string, at least
     *                 {@link #perTransactionMax(String)}
     * @return this action
     */
    public IdentityAgentMandateAction totalMax(String totalMax) {
        this.totalMax = totalMax;
        return this;
    }

    /**
     * @param maxCount {@code limits.maxCount}: the most uses of this action, 1-1,000,000
     * @return this action
     */
    public IdentityAgentMandateAction maxCount(int maxCount) {
        this.maxCount = maxCount;
        return this;
    }

    /**
     * @param accountRefs {@code limits.dataScope.accountRefs}: the accounts the action may read (1-50 references)
     * @return this action
     */
    public IdentityAgentMandateAction accountRefs(List<String> accountRefs) {
        this.accountRefs = copy(accountRefs);
        return this;
    }

    /**
     * @param lookbackDays {@code limits.dataScope.lookbackDays}: how many days back the action may read, 1-3660
     * @return this action
     */
    public IdentityAgentMandateAction lookbackDays(int lookbackDays) {
        this.lookbackDays = lookbackDays;
        return this;
    }

    /**
     * @param recipientRefs {@code limits.allowList.recipientRefs}: allowed recipients (1-50 references)
     * @return this action
     */
    public IdentityAgentMandateAction recipientRefs(List<String> recipientRefs) {
        this.recipientRefs = copy(recipientRefs);
        return this;
    }

    /**
     * @param instrumentRefs {@code limits.allowList.instrumentRefs}: allowed instruments (1-50 references)
     * @return this action
     */
    public IdentityAgentMandateAction instrumentRefs(List<String> instrumentRefs) {
        this.instrumentRefs = copy(instrumentRefs);
        return this;
    }

    /**
     * @param institutionRefs {@code limits.allowList.institutionRefs}: allowed institutions (1-50 references)
     * @return this action
     */
    public IdentityAgentMandateAction institutionRefs(List<String> institutionRefs) {
        this.institutionRefs = copy(institutionRefs);
        return this;
    }

    /**
     * @param requiresConfirmation whether evidence for this action carries "user confirmation required"; without it
     *                             the catalog default applies
     * @return this action
     */
    public IdentityAgentMandateAction requiresConfirmation(boolean requiresConfirmation) {
        this.requiresConfirmation = requiresConfirmation;
        return this;
    }

    /**
     * @param requireBodyBound whether, for this action, the agent's signature must cover the request body; overrides
     *                         {@link IdentityAgentMandateRequest#integrity(boolean)} of the mandate
     * @return this action
     */
    public IdentityAgentMandateAction requireBodyBound(boolean requireBodyBound) {
        this.requireBodyBound = requireBodyBound;
        return this;
    }

    private static List<String> copy(List<String> values) {
        return values == null ? null : new ArrayList<>(values);
    }

    /** @return a description without values */
    @Override
    public String toString() {
        return "IdentityAgentMandateAction{…}";
    }
}
