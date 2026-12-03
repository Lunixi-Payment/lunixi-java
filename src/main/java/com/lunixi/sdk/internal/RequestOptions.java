package com.lunixi.sdk.internal;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Per-call request options.
 *
 * <p>SDK internals; a feature client builds these, callers do not.
 */
public final class RequestOptions {

    private static final RequestOptions NONE = new RequestOptions(false, null, Map.of(), true, null, null, true,
            null);

    private final boolean stepUp;
    private final String idempotencyKey;
    private final Map<String, String> query;
    private final boolean retry;
    private final String actorId;
    private final String bearer;
    private final boolean reauth;
    private final String endUserIp;

    private RequestOptions(boolean stepUp, String idempotencyKey, Map<String, String> query, boolean retry,
                           String actorId, String bearer, boolean reauth, String endUserIp) {
        this.stepUp = stepUp;
        this.idempotencyKey = idempotencyKey;
        this.query = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(query));
        this.retry = retry;
        this.actorId = actorId;
        this.bearer = bearer;
        this.reauth = reauth;
        this.endUserIp = endUserIp;
    }

    /** @return options for a plain bearer-authenticated call with no query string */
    public static RequestOptions none() {
        return NONE;
    }

    /** @return a new builder */
    public static Builder builder() {
        return new Builder();
    }

    /** Whether the call carries the per-request Ed25519 signature. */
    public boolean stepUp() {
        return stepUp;
    }

    /** The {@code Idempotency-Key} header value, or {@code null}. */
    public String idempotencyKey() {
        return idempotencyKey;
    }

    /** The query parameters, in insertion order. */
    public Map<String, String> query() {
        return query;
    }

    /**
     * Whether the transport may retry this call by itself (default {@code true}). A caller that runs its own
     * attempt loop — and must know the outcome of every attempt — turns it off. The {@code 401}
     * re-authentication is unaffected.
     */
    public boolean retry() {
        return retry;
    }

    /** @return the {@code X-Actor-Id} value (the person in the organization acting), or {@code null} */
    public String actorId() {
        return actorId;
    }

    /**
     * The token sent as {@code Authorization: Bearer} instead of the merchant access token (the wallet customer
     * session of the portal routes, which also carry the signature), or {@code null}. With a bearer a {@code 401} is
     * thrown to the caller, never answered by minting a merchant token.
     */
    public String bearer() {
        return bearer;
    }

    /**
     * Whether a {@code 401} is answered by re-authenticating once (default {@code true}). Off for routes where a
     * {@code 401} is a verdict on the request, not on the token.
     */
    public boolean reauth() {
        return reauth;
    }

    /** @return the {@code X-Lunixi-End-User-Ip} value (a signal only; not signed), or {@code null} */
    public String endUserIp() {
        return endUserIp;
    }

    /** Builder for {@link RequestOptions}. */
    public static final class Builder {

        private boolean stepUp;
        private String idempotencyKey;
        private boolean retry = true;
        private String actorId;
        private String bearer;
        private boolean reauth = true;
        private String endUserIp;
        private final Map<String, String> query = new LinkedHashMap<>();

        private Builder() {
        }

        /**
         * @param stepUp {@code true} for a route that is authenticated by the
         *               per-request signature rather than by the bearer token alone
         * @return this builder
         */
        public Builder stepUp(boolean stepUp) {
            this.stepUp = stepUp;
            return this;
        }

        /**
         * @param idempotencyKey the idempotency key, or {@code null}. Setting one
         *                       also makes the call eligible for an automatic retry.
         * @return this builder
         */
        public Builder idempotencyKey(String idempotencyKey) {
            this.idempotencyKey = idempotencyKey == null || idempotencyKey.isBlank() ? null : idempotencyKey;
            return this;
        }

        /**
         * @param retry {@code false} to send this call once, without the transport's automatic retry
         * @return this builder
         */
        public Builder retry(boolean retry) {
            this.retry = retry;
            return this;
        }

        /**
         * Adds a query parameter, skipping a null or empty value.
         *
         * @param name  the parameter name
         * @param value the value
         * @return this builder
         */
        public Builder query(String name, Object value) {
            if (value != null) {
                String text = String.valueOf(value);
                if (!text.isEmpty()) {
                    query.put(name, text);
                }
            }
            return this;
        }

        /**
         * Sends {@code X-Actor-Id}: the person in the organization acting, on endpoints that record a person's
         * action. Validated by the operation that needs it.
         *
         * @param actorId the actor id, or {@code null} for none
         * @return this builder
         */
        public Builder actorId(String actorId) {
            this.actorId = actorId == null || actorId.isBlank() ? null : actorId;
            return this;
        }

        /**
         * @param bearer the token sent as {@code Authorization: Bearer} instead of the merchant token, or
         *               {@code null}
         * @return this builder
         */
        public Builder bearer(String bearer) {
            this.bearer = bearer == null || bearer.isBlank() ? null : bearer;
            return this;
        }

        /**
         * @param reauth {@code false} to throw a {@code 401} at once instead of re-authenticating
         * @return this builder
         */
        public Builder reauth(boolean reauth) {
            this.reauth = reauth;
            return this;
        }

        /**
         * @param endUserIp the end user's IP, sent as {@code X-Lunixi-End-User-Ip}, or {@code null}
         * @return this builder
         */
        public Builder endUserIp(String endUserIp) {
            this.endUserIp = endUserIp == null || endUserIp.isBlank() ? null : endUserIp;
            return this;
        }

        /** @return the options */
        public RequestOptions build() {
            return new RequestOptions(stepUp, idempotencyKey, Map.copyOf(query).isEmpty()
                    ? Map.of()
                    : new LinkedHashMap<>(query), retry, actorId, bearer, reauth, endUserIp);
        }
    }
}
