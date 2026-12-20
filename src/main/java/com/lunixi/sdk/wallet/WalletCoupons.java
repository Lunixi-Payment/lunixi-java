package com.lunixi.sdk.wallet;

import java.util.Map;

import com.lunixi.sdk.http.Envelope;

/**
 * Coupons: redeem, the end user's coupons, campaign coupon codes and redemptions. Reached as
 * {@code client.wallet().coupons()}.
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
     * @param filters {@code campaignId}, {@code endUserId}, {@code status}, {@code limit}
     * @return the page
     */
    public WalletPage listRedemptions(Map<String, ?> filters) {
        return new WalletPage(invoker.call("listCouponRedemptions", Map.of(), filters, null, null));
    }

    /** @return the first page without filters */
    public WalletPage listRedemptions() {
        return listRedemptions(Map.of());
    }
}
