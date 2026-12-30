package dev.cheesecosmetic.net;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.zip.GZIPInputStream;

public final class HttpTransport {
    public static final int MAX_JSON = 4 * 1024 * 1024;
    public static final int MAX_ASSET = 8 * 1024 * 1024;
    public static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    public static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(15);

    public record Response(int status, byte[] body, Map<String, java.util.List<String>> headers) {
        public String header(String name) {
            for (Map.Entry<String, java.util.List<String>> entry : headers.entrySet()) {
                if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(name) && !entry.getValue().isEmpty()) {
                    return entry.getValue().get(0);
                }
            }
            return null;
        }
    }

    private final String apiRoot;
    private final String apiHost;
    private final boolean dev;
    private final String userAgent;
    private final HttpClient client;

    public HttpTransport(String apiRoot, boolean dev, String userAgent) {
        this.dev = dev;
        this.userAgent = userAgent;
        this.apiRoot = normalizeApiRoot(apiRoot, dev);
        this.apiHost = URI.create(this.apiRoot).getHost();
        HttpClient.Builder builder = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER);
        ProxySelector proxy = explicitProxy();
        if (proxy != null) builder.proxy(proxy);
        this.client = builder.build();
    }

    /**
     * Optional proxy from environment, e.g. HTTPS_PROXY=http://127.0.0.1:10809.
     * Without it HttpClient uses the JVM default selector (system proxy when
     * -Djava.net.useSystemProxies=true is passed by the launcher).
     */
    public static ProxySelector explicitProxy() {
        String raw = firstEnv("CHEESECOSMETIC_PROXY", "HTTPS_PROXY", "https_proxy", "ALL_PROXY", "all_proxy", "HTTP_PROXY", "http_proxy");
        if (raw == null) return null;
        try {
            String value = raw.trim();
            if (!value.contains("://")) value = "http://" + value;
            URI uri = URI.create(value);
            String host = uri.getHost();
            int port = uri.getPort();
            if (host == null || host.isEmpty()) return null;
            if (port <= 0) port = "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
            return ProxySelector.of(new InetSocketAddress(host, port));
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String firstEnv(String... names) {
        for (String name : names) {
            String value = System.getenv(name);
            if (value != null && !value.isBlank()) return value;
        }
        return null;
    }

    public String apiRoot() {
        return apiRoot;
    }

    public String apiHost() {
        return apiHost;
    }

    public static String normalizeApiRoot(String raw, boolean dev) {
        String value = raw == null ? "" : raw.trim();
        while (value.endsWith("/")) value = value.substring(0, value.length() - 1);
        URI uri;
        try {
            uri = URI.create(value);
        } catch (Exception e) {
            throw new IllegalArgumentException("invalid api root");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        String host = uri.getHost();
        if (host == null || host.isEmpty()) throw new IllegalArgumentException("invalid api root host");
        if (uri.getUserInfo() != null) throw new IllegalArgumentException("api root with userinfo is not allowed");
        if (!"https".equals(scheme)) {
            if (!(dev && "http".equals(scheme) && isLoopback(host))) {
                throw new IllegalArgumentException("api root must use https");
            }
        }
        if (uri.getQuery() != null || uri.getFragment() != null) throw new IllegalArgumentException("api root with query/fragment");
        return value;
    }

    public static boolean isLoopback(String host) {
        if (host == null) return false;
        String h = host.toLowerCase(Locale.ROOT);
        return h.equals("localhost") || h.equals("127.0.0.1") || h.equals("::1") || h.equals("[::1]");
    }

    public static boolean isPrivateHost(String host) {
        if (host == null) return true;
        String h = host.toLowerCase(Locale.ROOT);
        if (isLoopback(h)) return true;
        if (h.startsWith("10.") || h.startsWith("192.168.") || h.startsWith("169.254.")) return true;
        if (h.startsWith("172.")) {
            String[] parts = h.split("\\.");
            if (parts.length > 1) {
                try {
                    int second = Integer.parseInt(parts[1]);
                    if (second >= 16 && second <= 31) return true;
                } catch (NumberFormatException ignored) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String baseDomain(String host) {
        if (host == null) return "";
        String h = host.toLowerCase(Locale.ROOT);
        if (isLoopback(h)) return h;

        if (h.matches("[0-9.]+") || h.contains(":")) return h;
        String[] labels = h.split("\\.");
        if (labels.length <= 2) return h;
        return labels[labels.length - 2] + "." + labels[labels.length - 1];
    }

    public boolean cdnAllowed(String url) {
        URI uri;
        try {
            uri = URI.create(url);
        } catch (Exception e) {
            return false;
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        String host = uri.getHost();
        if (host == null || host.isEmpty() || uri.getUserInfo() != null) return false;
        if (!"https".equals(scheme)) {
            if (!(dev && "http".equals(scheme) && isLoopback(host))) return false;
        }
        if (uri.getPort() != -1 && uri.getPort() != 443 && !(dev && isLoopback(host))) return false;
        if (isLoopback(host)) return dev;
        if (isPrivateHost(host)) return false;
        if (host.equalsIgnoreCase(apiHost)) return true;
        String base = baseDomain(apiHost);
        if (base.isEmpty()) return false;
        return host.equalsIgnoreCase(base) || host.toLowerCase(Locale.ROOT).endsWith("." + base);
    }

    private static String encodePathSegment(String segment) {
        return URLEncoder.encode(segment, StandardCharsets.UTF_8).replace("+", "%20");
    }

    public String apiUrl(String path) {
        return apiRoot + path;
    }

    public Response get(String url, String bearer, String ifNoneMatch, int maxBytes, Duration timeout) throws ApiException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
            .GET()
            .timeout(timeout == null ? REQUEST_TIMEOUT : timeout)
            .header("User-Agent", userAgent)
            .header("Accept", "application/json")
            .header("Accept-Encoding", "gzip");
        if (bearer != null && !bearer.isEmpty()) builder.header("Authorization", "Bearer " + bearer);
        if (ifNoneMatch != null && !ifNoneMatch.isEmpty()) builder.header("If-None-Match", ifNoneMatch);
        return send(builder.build(), maxBytes);
    }

    public Response postJson(String url, String bearer, String json, int maxBytes, Duration timeout) throws ApiException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
            .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
            .timeout(timeout == null ? REQUEST_TIMEOUT : timeout)
            .header("User-Agent", userAgent)
            .header("Accept", "application/json")
            .header("Accept-Encoding", "gzip")
            .header("Content-Type", "application/json");
        if (bearer != null && !bearer.isEmpty()) builder.header("Authorization", "Bearer " + bearer);
        return send(builder.build(), maxBytes);
    }

    private Response send(HttpRequest request, int maxBytes) throws ApiException {
        HttpResponse<InputStream> response;
        try {
            response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(ApiException.Kind.NETWORK, "request interrupted", e);
        } catch (IOException | RuntimeException e) {
            throw new ApiException(ApiException.Kind.NETWORK, "network error", e);
        }
        int status = response.statusCode();
        try (InputStream raw = response.body()) {
            if (status == 304) {
                return new Response(304, new byte[0], response.headers().map());
            }
            byte[] body;
            String encoding = response.headers().firstValue("Content-Encoding").orElse("");
            if (encoding.toLowerCase(Locale.ROOT).contains("gzip")) {
                try (InputStream unzipped = new GZIPInputStream(raw)) {
                    body = readLimited(unzipped, maxBytes);
                } catch (IOException e) {
                    throw new ApiException(ApiException.Kind.NETWORK, "response read failed", e);
                }
            } else {
                body = readLimited(raw, maxBytes);
            }
            if (status == 401) throw new ApiException(ApiException.Kind.AUTH, 401, "unauthorized");
            if (status == 403) throw new ApiException(ApiException.Kind.FORBIDDEN, 403, "forbidden");
            if (status < 200 || status >= 300) throw new ApiException(ApiException.Kind.HTTP, status, "http " + status);
            return new Response(status, body, response.headers().map());
        } catch (ApiException e) {
            throw e;
        } catch (IOException e) {
            throw new ApiException(ApiException.Kind.NETWORK, "response read failed", e);
        }
    }

    private static byte[] readLimited(InputStream in, int maxBytes) throws IOException, ApiException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.min(8192, maxBytes));
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = in.read(buffer)) != -1) {
            total += read;
            if (total > maxBytes) throw new ApiException(ApiException.Kind.TOO_LARGE, "response too large");
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    public Response getCdn(String url, int maxBytes, Duration timeout) throws ApiException {
        if (!cdnAllowed(url)) throw new ApiException(ApiException.Kind.BLOCKED_HOST, "host is not allowed");
        return get(url, null, null, maxBytes, timeout);
    }

    public String userAgent() {
        return userAgent;
    }

    public boolean dev() {
        return dev;
    }

    public String modelPath(String modelId) {
        return "/cosmetics/models/" + encodePathSegment(modelId);
    }

    public String envelopePath(String assetId) {
        return "/cosmetics/assets/" + encodePathSegment(assetId) + "/envelope";
    }

    public String catalogPath(String lang) {
        return "/cosmetics/catalog?lang=" + encodePathSegment(lang == null || lang.isBlank() ? "en" : lang);
    }
}
