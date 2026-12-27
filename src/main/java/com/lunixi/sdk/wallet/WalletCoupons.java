package com.lunixi.sdk.wallet;

import java.util.Map;

import com.lunixi.sdk.http.Envelope;

/**
 * Coupons: redeem, "get the code", the end user's coupons, campaign coupon codes, redemptions and partner coupons.
 * Reached as {@code client.wallet().coupons()}. Coupon and campaign reads carry {@code redemptionChannel}
 * ({@link WalletValues.CouponRedemptionChannel}) and {@code partnerName}.
 */
public final class WalletCoupons {

    private final WalletInvoker invoker;

    WalletCoupons(WalletInvoker invoker) {
        this.invoker = invoker;
    }

    /**
     * Redeems a coupon code (or coupon QR) for an end user ({@code POST /wallet/coupons/redeem}).
     *
     * @param request {@code programId}, {@code endUserId}; optional {@code couponCode}, {@code qrPayload},
     *     {@code channel}, {@code requestRef}
     * @param idempotencyKey required
     * @return the answer ({@code data})
     */
    public Map<String, Object> redeem(Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("redeemCoupon", Map.of(), null, request, idempotencyKey));
    }

    /**
     * "Get the code" for an end user ({@code POST /wallet/campaigns/:campaignId/claim-code}, permission
     * {@code wallet:reward:event}; no {@code Idempotency-Key}). The same {@code requestRef} returns the same code; when
     * no code is left the gateway answers 409 {@code WALLET_COUPON_OUT_OF_STOCK}. A claim sends
     * {@code wallet.coupon.claimed} (without the code itself).
     *
     * @param campaignId the coupon campaign id
     * @param request {@code programId}, {@code endUserId}; optional {@code requestRef} (at most 128 printable ASCII,
     *     no spaces), {@code language} (at most 16)
     * @return {@code coupon} ({@code code}, {@code campaignId}, {@code title}, {@code description}, {@code imageUrl},
     *     {@code validUntil}, {@code redemptionChannel}, {@code partnerName}) or null, and {@code alreadyClaimed}
     *     ({@code data})
     */
    public Map<String, Object> claimCode(String campaignId, Map<String, ?> request) {
        return Envelope.data(invoker.call("claimCouponCode",
                WalletInvoker.path("campaignId", campaignId), null, request, null));
    }

    /**
     * The end user's coupons ({@code GET /wallet/end-users/:endUserId/coupons}).
     *
     * @param endUserId the end user id
     * @param filters {@code programId}, {@code language} ({@code programId} required)
     * @return the page
     */
    public WalletPage listForEndUser(String endUserId, Map<String, ?> filters) {
        return new WalletPage(invoker.call("listEndUserCoupons",
                WalletInvoker.path("endUserId", endUserId), filters, null, null));
    }

    /**
     * Adds a coupon code to a coupon campaign ({@code POST /wallet/campaigns/:campaignId/coupon-codes}).
     *
     * @param campaignId the campaign id
     * @param request {@code code}; optional {@code maxRedemptions}, {@code validFrom}, {@code validUntil}
     * @return the answer ({@code data})
     */
    public Map<String, Object> createCode(String campaignId, Map<String, ?> request) {
        return Envelope.data(invoker.call("createCouponCode",
                WalletInvoker.path("campaignId", campaignId), null, request, null));
    }

    /**
     * Generates a batch of coupon codes. The same key never generates a second batch
     * ({@code POST /wallet/campaigns/:campaignId/coupon-codes/generate}).
     *
     * @param campaignId the campaign id
     * @param request {@code count}; optional {@code length}, {@code prefix}, {@code validFrom}, {@code validUntil}
     * @param idempotencyKey required
     * @return the answer ({@code data})
     */
    public Map<String, Object> generateCodes(String campaignId, Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("generateCouponCodes",
                WalletInvoker.path("campaignId", campaignId), null, request, idempotencyKey));
    }

    /**
     * The coupon codes of a campaign ({@code GET /wallet/campaigns/:campaignId/coupon-codes}).
     *
     * @param campaignId the campaign id
     * @param filters {@code status}, {@code batchId}, {@code beforeId}, {@code limit}
     * @return the page
     */
    public WalletPage listCodes(String campaignId, Map<String, ?> filters) {
        return new WalletPage(invoker.call("listCouponCodes",
                WalletInvoker.path("campaignId", campaignId), filters, null, null));
    }

    /** @return the first page without filters */
    public WalletPage listCodes(String campaignId) {
        return listCodes(campaignId, Map.of());
    }

    /**
     * Activates or deactivates a coupon code ({@code POST /wallet/coupon-codes/:couponCodeId/status}).
     *
     * @param couponCodeId the coupon code id
     * @param request {@code status}
     * @return the answer ({@code data})
     */
    public Map<String, Object> setCodeStatus(String couponCodeId, Map<String, ?> request) {
        return Envelope.data(invoker.call("setCouponCodeStatus",
                WalletInvoker.path("couponCodeId", couponCodeId), null, request, null));
    }

    /**
     * The QR payload of a coupon code ({@code GET /wallet/coupon-codes/:couponCodeId/qr}).
     *
     * @param couponCodeId the coupon code id
     * @return the answer ({@code data})
     */
    public Map<String, Object> getCodeQr(String couponCodeId) {
        return Envelope.data(invoker.call("getCouponCodeQr", WalletInvoker.path("couponCodeId", couponCodeId)));
    }

    /**
     * Coupon redemptions ({@code GET /wallet/coupon-redemptions}).
     *
     * @param filters {@code campaignId}, {@code endUserId}, {@code status}, {@code limit}, {@code channel}
     *     ({@code APP}, {@code QR}, {@code API}, {@code PANEL}, {@code PAYMENT}, {@code PARTNER})
     * @return the page
     */
    public WalletPage listRedemptions(Map<String, ?> filters) {
        return new WalletPage(invoker.call("listCouponRedemptions", Map.of(), filters, null, null));
    }

    /** @return the first page without filters */
    public WalletPage listRedemptions() {
        return listRedemptions(Map.of());
    }

    /**
     * Checks a partner coupon ({@code POST /wallet/coupons/partner/verify}; a partner key, permission
     * {@code wallet:coupon:partner}; no {@code Idempotency-Key}).
     *
     * @param request {@code programId}, {@code couponCode} (4-40 of {@code [A-Za-z0-9 -]}; spaces and dashes are
     *     dropped)
     * @return {@code coupon} ({@code couponCode}, {@code campaignId}, {@code campaignName}, {@code partnerName},
     *     {@code status} ({@link WalletValues.PartnerCouponStatus}), {@code validUntil}, {@code claimedAt},
     *     {@code redemptionId}, {@code redeemedAt}, {@code partnerReference}) or null ({@code data})
     */
    public Map<String, Object> verifyPartner(Map<String, ?> request) {
        return Envelope.data(invoker.call("verifyPartnerCoupon", Map.of(), null, request, null));
    }

    /**
     * Redeems a partner coupon ({@code POST /wallet/coupons/partner/redeem}; a partner key, permission
     * {@code wallet:coupon:partner}). Sent again with the same {@code partnerReference} it returns the same
     * redemption with {@code replayed: true}; with another reference 409 {@code WALLET_COUPON_ALREADY_REDEEMED}.
     *
     * @param request {@code programId}, {@code couponCode}; optional {@code partnerReference} (at most 128)
     * @param idempotencyKey required
     * @return {@code coupon} (as {@link #verifyPartner}) and {@code replayed} ({@code data})
     */
    public Map<String, Object> redeemPartner(Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("redeemPartnerCoupon", Map.of(), null, request, idempotencyKey));
    }
}
