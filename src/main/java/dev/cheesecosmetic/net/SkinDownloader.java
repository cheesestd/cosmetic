package dev.cheesecosmetic.net;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** Reliable downloader for vanilla HttpTexture (player skins/capes) behind HTTP, SOCKS or TUN proxies. */
public final class SkinDownloader {
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(7);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(18);
    private static final HttpClient SYSTEM = HttpClient.newBuilder()
        .connectTimeout(CONNECT_TIMEOUT)
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build();
    private static final HttpClient DIRECT = HttpClient.newBuilder()
        .connectTimeout(CONNECT_TIMEOUT)
        .followRedirects(HttpClient.Redirect.NORMAL)
        .proxy(HttpClient.Builder.NO_PROXY)
        .build();

    private SkinDownloader() {
    }

    public static byte[] download(URL url, int maxBytes) throws IOException {
        URI uri;
        try {
            uri = url.toURI();
        } catch (Exception e) {
            throw new IOException("bad url", e);
        }
        List<HttpClient> clients = new ArrayList<>();
        ProxySelector explicit = HttpTransport.explicitProxy();
        if (explicit != null) {
            try {
                clients.add(HttpClient.newBuilder()
                    .connectTimeout(CONNECT_TIMEOUT)
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .proxy(explicit)
                    .build());
            } catch (RuntimeException ignored) {
            }
        }
        clients.add(SYSTEM);
        clients.add(DIRECT);

        Throwable last = null;
        for (HttpClient client : clients) {
            try {
                HttpRequest request = HttpRequest.newBuilder(uri)
                    .GET()
                    .timeout(REQUEST_TIMEOUT)
                    .header("User-Agent", UserAgent.VALUE)
                    .header("Accept", "image/png,image/*")
                    .build();
                HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
                int status = response.statusCode();
                try (InputStream in = response.body()) {
                    if (status >= 200 && status < 300) return readLimited(in, maxBytes);
                    last = new IOException("http " + status);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                last = e;
            } catch (Throwable t) {
                last = t;
            }
        }

        try {
            ProxySelector selector = ProxySelector.getDefault();
            if (selector != null) {
                int port = uri.getPort() > 0 ? uri.getPort() : 443;
                for (Proxy proxy : selector.select(URI.create("socket://" + uri.getHost() + ":" + port))) {
                    if (proxy == null || proxy.type() != Proxy.Type.SOCKS
                        || !(proxy.address() instanceof InetSocketAddress)) continue;
                    try {
                        return downloadViaConnection(url, proxy, maxBytes);
                    } catch (Throwable t) {
                        last = t;
                    }
                }
            }
        } catch (Throwable t) {
            last = t;
        }

        throw new IOException("skin download failed: " + (last == null ? "unknown" : last.getMessage()), last);
    }

    private static byte[] downloadViaConnection(URL url, Proxy proxy, int maxBytes) throws IOException {
        URLConnection connection = url.openConnection(proxy);
        connection.setConnectTimeout((int) CONNECT_TIMEOUT.toMillis());
        connection.setReadTimeout((int) REQUEST_TIMEOUT.toMillis());
        if (!(connection instanceof HttpURLConnection http)) throw new IOException("not http");
        http.setInstanceFollowRedirects(false);
        http.setRequestProperty("User-Agent", UserAgent.VALUE);
        http.setRequestProperty("Accept", "image/png,image/*");
        try {
            int status = http.getResponseCode();
            if (status < 200 || status >= 300) throw new IOException("http " + status);
            try (InputStream in = http.getInputStream()) {
                return readLimited(in, maxBytes);
            }
        } finally {
            http.disconnect();
        }
    }

    private static byte[] readLimited(InputStream in, int maxBytes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(16384);
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = in.read(buffer)) != -1) {
            total += read;
            if (total > maxBytes) throw new IOException("response too large");
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }
}
