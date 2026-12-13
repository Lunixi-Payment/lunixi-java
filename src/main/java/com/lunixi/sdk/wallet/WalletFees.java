package com.lunixi.sdk.wallet;

import java.util.Map;

import com.lunixi.sdk.http.Envelope;

/** Fee quotes ({@code client.wallet().fees()}). */
public final class WalletFees {

    private final WalletInvoker invoker;

    WalletFees(WalletInvoker invoker) {
        this.invoker = invoker;
    }

    /**
     * The fee, tax and total charge an operation would cost ({@code POST /wallet/fees/quote}), and why: the fee rule
     * applied ({@code appliedRuleKey}, {@code appliedRuleName}), {@code resultKind}
     * ({@link WalletValues.FeeResultKind}), the default fee without the rule ({@code tariffFee}), {@code clamp} and
     * the customer's remaining free allowance ({@code allowance}). With {@code endUserId} the answer carries a signed
     * {@code feeQuoteToken} to send back when starting the operation.
     *
     * <p>Card spending ({@code operationType} {@code CARD_AUTH}): the optional {@code merchantCode} (4 digits),
     * {@code spendRegion} ({@link WalletValues.FeeSpendRegion}) and {@code cardEntryMode}
     * ({@link WalletValues.FeeCardEntryMode}) give the fee a real card spend would be charged; a field left out
     * counts as not provided with the spend. With another {@code operationType} the gateway refuses them (400
     * {@code WALLET_VALIDATION}).
     *
     * <p>Card top-up ({@code TOPUP_CARD}): {@code amountTooLow} is {@code true} when fee + tax is not less than the
     * amount; starting that top-up is refused (422 {@link WalletValues.FeeErrorCode#TOPUP_AMOUNT_TOO_LOW}, the card
     * is not charged).
     *
     * @param request {@code programId}, {@code operationType} ({@link WalletValues.FeeOperationType}),
     *     {@code currency}, {@code amount}; optional {@code at}, {@code endUserId}, {@code rail}
     *     ({@link WalletValues.FeeRail}), {@code recipientType}, {@code merchantEndUserId}; card spending only:
     *     {@code merchantCode}, {@code spendRegion}, {@code cardEntryMode}
     * @return the quote ({@code data})
     */
    public Map<String, Object> quote(Map<String, ?> request) {
        return Envelope.data(invoker.call("quoteFees", Map.of(), null, request, null));
    }
}
