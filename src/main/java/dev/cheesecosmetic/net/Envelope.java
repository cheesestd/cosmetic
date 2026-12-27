package dev.cheesecosmetic.net;

public record Envelope(
    String id,
    String kind,
    String url,
    String sha256,
    long bytes,
    String mime,
    String alg,
    String wrap,
    String wrapSalt,
    String wrapInfo,
    String wrapNonce,
    String wrappedKey,
    int keyVersion
) {
}
