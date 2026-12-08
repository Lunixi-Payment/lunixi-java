package com.lunixi.sdk.identity;

/**
 * The agent's HTTP message signature, forwarded exactly as it reached your server: the {@code Signature},
 * {@code Signature-Input} and {@code Signature-Agent} headers and the request's method, host and path.
 *
 * <pre>
 * IdentityAgentHttpSignature.of(request.getMethod(), request.getServerName(), request.getRequestURI())
 *         .signature(request.getHeader("Signature"))
 *         .signatureInput(request.getHeader("Signature-Input"))
 *         .signatureAgent(request.getHeader("Signature-Agent"))
 *         // When the signature covers the request body:
 *         .contentDigest(request.getHeader("Content-Digest"))
 *         .bodyDigest(IdentityAgentsClient.contentDigest(bodyBytes));
 * </pre>
 *
 * <p>The raw body is never sent: {@code bodyDigest} is the digest you computed over the body you received. The answer
 * then carries {@code bodyBound} (true when the verified signature covers {@code content-digest} and that header
 * matches your digest) and, when bound, {@code bodyDigestAlgorithm}. {@link #toString()} never prints the headers.
 */
public final class IdentityAgentHttpSignature {

    final String method;
    final String authority;
    final String path;
    String signature;
    String signatureInput;
    String signatureAgent;
    String query;
    String contentDigest;
    String bodyDigest;

    private IdentityAgentHttpSignature(String method, String authority, String path) {
        this.method = method;
        this.authority = authority;
        this.path = path;
    }

    /**
     * @param method    the request method ({@code POST}); sent upper-cased
     * @param authority the host the agent addressed ({@code shop.example.com}); checked against your registered
     *                  origins
     * @param path      the request path, starting with {@code /} (a query in it is split off by the server)
     * @return the signature without headers
     */
    public static IdentityAgentHttpSignature of(String method, String authority, String path) {
        return new IdentityAgentHttpSignature(method, authority, path);
    }

    /**
     * @param signature the {@code Signature} header, as received (at most 8192 characters)
     * @return this signature
     */
    public IdentityAgentHttpSignature signature(String signature) {
        this.signature = signature;
        return this;
    }

    /**
     * @param signatureInput the {@code Signature-Input} header, as received (at most 8192 characters)
     * @return this signature
     */
    public IdentityAgentHttpSignature signatureInput(String signatureInput) {
        this.signatureInput = signatureInput;
        return this;
    }

    /**
     * @param signatureAgent the {@code Signature-Agent} header, as received (at most 8192 characters)
     * @return this signature
     */
    public IdentityAgentHttpSignature signatureAgent(String signatureAgent) {
        this.signatureAgent = signatureAgent;
        return this;
    }

    /**
     * @param query the raw query string; a leading {@code ?} is dropped
     * @return this signature
     */
    public IdentityAgentHttpSignature query(String query) {
        this.query = query;
        return this;
    }

    /**
     * @param contentDigest the {@code Content-Digest} header, as received (at most 8192 characters); required by the
     *                      server when the signature covers {@code content-digest}
     * @return this signature
     */
    public IdentityAgentHttpSignature contentDigest(String contentDigest) {
        this.contentDigest = contentDigest;
        return this;
    }

    /**
     * @param bodyDigest the digest you computed over the body you received, one member in {@code Content-Digest}
     *                   syntax ({@code sha-256=:<base64>:} or {@code sha-512=:<base64>:}, at most 160 characters);
     *                   {@link IdentityAgentsClient#contentDigest(byte[])} builds it
     * @return this signature
     */
    public IdentityAgentHttpSignature bodyDigest(String bodyDigest) {
        this.bodyDigest = bodyDigest;
        return this;
    }

    /** @return a description without header values */
    @Override
    public String toString() {
        return "IdentityAgentHttpSignature{…}";
    }
}
