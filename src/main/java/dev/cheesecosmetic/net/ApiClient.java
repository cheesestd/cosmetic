package dev.cheesecosmetic.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;

public final class ApiClient {
    private final HttpTransport transport;
    private final String userAgent;

    public record CatalogResult(boolean notModified, byte[] body, String etag) {
    }

    public ApiClient(HttpTransport transport) {
        this.transport = transport;
        this.userAgent = transport.userAgent();
    }

    public HttpTransport transport() {
        return transport;
    }

    public String userAgent() {
        return userAgent;
    }

    public CatalogResult getCatalog(String token, String lang, String etag) throws ApiException {
        HttpTransport.Response response = transport.get(transport.apiUrl(transport.catalogPath(lang)), token, etag,
            HttpTransport.MAX_JSON, java.time.Duration.ofSeconds(30));
        if (response.status() == 304) return new CatalogResult(true, response.body(), etag);
        return new CatalogResult(false, response.body(), response.header("ETag"));
    }

    public byte[] postEquipped(String token, List<String> players) throws ApiException {
        JsonObject body = new JsonObject();
        JsonArray arr = new JsonArray();
        for (int i = 0; i < players.size() && i < 100; i++) arr.add(players.get(i));
        body.add("players", arr);
        HttpTransport.Response response = transport.postJson(transport.apiUrl("/cosmetics/equipped"), token, body.toString(),
            HttpTransport.MAX_JSON, HttpTransport.REQUEST_TIMEOUT);
        return response.body();
    }

    public byte[] getModel(String token, String modelId) throws ApiException {
        HttpTransport.Response response = transport.get(transport.apiUrl(transport.modelPath(modelId)), token, null,
            HttpTransport.MAX_JSON, HttpTransport.REQUEST_TIMEOUT);
        return response.body();
    }

    public Envelope getEnvelope(String token, String assetId) throws ApiException {
        if (!Epa.validAssetId(assetId)) throw new ApiException(ApiException.Kind.FORMAT, "invalid asset id");
        HttpTransport.Response response = transport.get(transport.apiUrl(transport.envelopePath(assetId.toLowerCase(java.util.Locale.ROOT))),
            token, null, 256 * 1024, HttpTransport.REQUEST_TIMEOUT);
        try {
            JsonElement parsed = JsonParser.parseString(new String(response.body(), java.nio.charset.StandardCharsets.UTF_8));
            if (!parsed.isJsonObject()) throw new ApiException(ApiException.Kind.FORMAT, "envelope is not an object");
            JsonObject obj = parsed.getAsJsonObject();
            String id = text(obj, "id");
            String url = text(obj, "url");
            String sha = text(obj, "sha256");
            String alg = text(obj, "alg");
            String wrap = text(obj, "wrap");
            String wrapSalt = text(obj, "wrapSalt");
            String wrapInfo = text(obj, "wrapInfo");
            String wrapNonce = text(obj, "wrapNonce");
            String wrappedKey = text(obj, "wrappedKey");
            if (url == null || sha == null || wrapSalt == null || wrapNonce == null || wrappedKey == null) {
                throw new ApiException(ApiException.Kind.FORMAT, "envelope is incomplete");
            }
            double bytes = obj.has("bytes") && obj.get("bytes").isJsonPrimitive() ? obj.get("bytes").getAsDouble() : 0;
            double keyVersion = obj.has("keyVersion") && obj.get("keyVersion").isJsonPrimitive() ? obj.get("keyVersion").getAsDouble() : 1;
            String mime = text(obj, "mime");
            String kind = text(obj, "kind");
            if (bytes > HttpTransport.MAX_ASSET) throw new ApiException(ApiException.Kind.TOO_LARGE, "asset too large");
            return new Envelope(
                id == null ? assetId : id,
                kind == null ? "" : kind,
                url,
                sha,
                (long) bytes,
                mime == null ? "application/octet-stream" : mime,
                alg == null ? "" : alg,
                wrap == null ? "" : wrap,
                wrapSalt,
                wrapInfo == null ? "" : wrapInfo,
                wrapNonce,
                wrappedKey,
                (int) keyVersion
            );
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException(ApiException.Kind.FORMAT, "envelope parse error", e);
        }
    }

    public byte[] fetchContainer(String url) throws ApiException {
        HttpTransport.Response response = transport.getCdn(url, HttpTransport.MAX_ASSET, java.time.Duration.ofSeconds(15));
        return response.body();
    }

    public byte[] fetchPreview(String url) throws ApiException {
        HttpTransport.Response response = transport.getCdn(url, 2 * 1024 * 1024, java.time.Duration.ofSeconds(15));
        return response.body();
    }

    public byte[] getEffects(String token) throws ApiException {
        HttpTransport.Response response = transport.get(transport.apiUrl("/cosmetics/effects"), token, null,
            HttpTransport.MAX_JSON, HttpTransport.REQUEST_TIMEOUT);
        return response.body();
    }

    private static String text(JsonObject obj, String key) {
        JsonElement e = obj.get(key);
        if (e == null || e.isJsonNull() || !e.isJsonPrimitive()) return null;
        String s = e.getAsString();
        return s.isEmpty() ? null : s;
    }

    public static List<String> normalisePlayerList(List<String> uuids) {
        List<String> out = new ArrayList<>();
        for (String uuid : uuids) {
            if (uuid == null) continue;
            String norm = dev.cheesecosmetic.data.CatalogParser.normalizeUuid(uuid);
            if (norm != null && !out.contains(norm)) out.add(norm);
            if (out.size() >= 100) break;
        }
        return out;
    }
}
