package dev.cheesecosmetic.net;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.UnknownServiceException;

/** Minimal HttpURLConnection backed by SkinDownloader so vanilla HttpTexture gets the same proxy fallbacks. */
public final class RobustHttpURLConnection extends HttpURLConnection {
    private final URL target;
    private byte[] body;
    private IOException failure;
    private boolean fetched;

    public RobustHttpURLConnection(URL url) {
        super(url);
        this.target = url;
    }

    private synchronized void fetch() throws IOException {
        if (fetched) {
            if (failure != null) throw failure;
            return;
        }
        fetched = true;
        try {
            body = SkinDownloader.download(target, 8 * 1024 * 1024);
            responseCode = 200;
        } catch (IOException e) {
            failure = e;
            responseCode = 502;
            throw e;
        }
    }

    @Override
    public void connect() throws IOException {
        fetch();
    }

    @Override
    public void disconnect() {
    }

    @Override
    public boolean usingProxy() {
        return false;
    }

    @Override
    public int getResponseCode() throws IOException {
        fetch();
        return responseCode;
    }

    @Override
    public String getResponseMessage() {
        return responseCode == 200 ? "OK" : "Error";
    }

    @Override
    public InputStream getInputStream() throws IOException {
        fetch();
        return new ByteArrayInputStream(body == null ? new byte[0] : body);
    }

    @Override
    public OutputStream getOutputStream() throws IOException {
        throw new UnknownServiceException("GET only");
    }

    @Override
    public String getHeaderField(String name) {
        if (name == null) return null;
        if (name.equalsIgnoreCase("content-type")) return "image/png";
        if (name.equalsIgnoreCase("content-length")) return String.valueOf(body == null ? 0 : body.length);
        return null;
    }
}
