package dev.cheesecosmetic.net;

import java.io.IOException;
import java.net.URI;
import java.util.Locale;

public final class SkinUrls {
    private SkinUrls() {
    }

    public static boolean allowed(String raw) {
        if (raw == null) return false;
        URI uri;
        try {
            uri = URI.create(raw);
        } catch (Exception e) {
            return false;
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        String host = uri.getHost();
        if (host == null || host.isEmpty() || uri.getUserInfo() != null) return false;
        if (!"https".equals(scheme)) return false;
        String lower = host.toLowerCase(Locale.ROOT);
        if (lower.startsWith("[") || lower.contains(":") || lower.matches("[0-9.]+")) return false;
        if (HttpTransport.isLoopback(lower) || HttpTransport.isPrivateHost(lower)) return false;
        if (lower.endsWith(".local") || lower.endsWith(".internal")) return false;
        int port = uri.getPort();
        return port == -1 || port == 443;
    }

    public static String normalize(String raw) throws IOException {
        if (raw == null) throw new IOException("empty skin url");
        URI uri;
        try {
            uri = URI.create(raw.trim());
        } catch (Exception e) {
            throw new IOException("invalid skin url");
        }
        if ("http".equalsIgnoreCase(uri.getScheme())) {
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            if (host.equals("textures.minecraft.net") || host.equals("textures.mojang.com")) {
                try {
                    uri = new URI("https", uri.getRawAuthority(), uri.getRawPath(), uri.getRawQuery(), null);
                } catch (Exception e) {
                    throw new IOException("invalid skin url");
                }
            }
        }
        String value = uri.toString();
        if (!allowed(value)) throw new IOException("skin host is not allowed");
        return value;
    }
}
