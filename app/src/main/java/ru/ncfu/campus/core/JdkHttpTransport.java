package ru.ncfu.campus.core;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.HttpCookie;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLSocketFactory;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** HttpURLConnection transport shared by Android and local JVM tests. */
public final class JdkHttpTransport implements HttpTransport {
    public interface ConnectionFactory {
        HttpURLConnection open(URL url) throws IOException;
    }
    private static final int MAX_REDIRECTS = 6;
    private final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ORIGINAL_SERVER);
    private final int connectTimeoutMs;
    private final int readTimeoutMs;
    private final SSLSocketFactory tls12Factory;
    private final ConnectionFactory connectionFactory;

    public JdkHttpTransport(int connectTimeoutMs, int readTimeoutMs) {
        this(connectTimeoutMs, readTimeoutMs, url -> (HttpURLConnection) url.openConnection());
    }

    public JdkHttpTransport(int connectTimeoutMs, int readTimeoutMs, ConnectionFactory connectionFactory) {
        this.connectTimeoutMs = connectTimeoutMs;
        this.readTimeoutMs = readTimeoutMs;
        this.connectionFactory = connectionFactory;
        try {
            this.tls12Factory = new ProtocolSocketFactory("TLSv1.2");
        } catch (Exception error) {
            throw new IllegalStateException("TLS provider unavailable", error);
        }
    }

    @Override
    public synchronized HttpResponse execute(HttpRequest original) throws IOException {
        IOException last = null;
        int attempts = original.retryable() ? 2 : 1;
        for (int attempt = 0; attempt < attempts; attempt++) {
            try {
                return executeOnce(original, attempt == 0);
            } catch (IOException error) {
                last = error;
                if (attempt + 1 < attempts) {
                    try { Thread.sleep(150L); } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw error;
                    }
                }
            }
        }
        throw last;
    }

    private HttpResponse executeOnce(HttpRequest original, boolean forceTls12) throws IOException {
        HttpRequest request = original;
        for (int redirect = 0; redirect <= MAX_REDIRECTS; redirect++) {
            HttpURLConnection connection = open(request, forceTls12);
            int status = connection.getResponseCode();
            Map<String, List<String>> responseHeaders = connection.getHeaderFields();
            cookies.put(request.uri(), responseHeaders);

            String location = connection.getHeaderField("Location");
            if (isRedirect(status) && location != null) {
                if (redirect == MAX_REDIRECTS) throw new IOException("Too many redirects");
                URI next = request.uri().resolve(location);
                if (!sameOrigin(request.uri(), next)) {
                    throw new IOException("Refusing cross-origin redirect from eCampus");
                }
                String nextMethod = status == 307 || status == 308 ? request.method() : "GET";
                byte[] nextBody = nextMethod.equals(request.method()) ? request.body() : new byte[0];
                connection.disconnect();
                request = new HttpRequest(nextMethod, next, request.headers(), nextBody,
                        request.retryable());
                continue;
            }

            byte[] body = readBody(status >= 400 ? connection.getErrorStream() : connection.getInputStream());
            URI finalUri = URI.create(connection.getURL().toString());
            connection.disconnect();
            return new HttpResponse(status, finalUri, responseHeaders, body);
        }
        throw new IOException("Redirect loop");
    }

    private HttpURLConnection open(HttpRequest request, boolean forceTls12) throws IOException {
        URL url = request.uri().toURL();
        HttpURLConnection connection = connectionFactory.open(url);
        if (forceTls12 && connection instanceof HttpsURLConnection) {
            ((HttpsURLConnection) connection).setSSLSocketFactory(tls12Factory);
        }
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(connectTimeoutMs);
        connection.setReadTimeout(readTimeoutMs);
        connection.setUseCaches(false);
        connection.setDoInput(true);
        connection.setRequestMethod(request.method());
        connection.setRequestProperty("User-Agent", EcampusApi.USER_AGENT);
        connection.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/json,image/avif,image/webp,*/*;q=0.8");
        connection.setRequestProperty("Accept-Language", "ru-RU,ru;q=0.9,en-US;q=0.8,en;q=0.7");
        connection.setRequestProperty("Connection", "close");
        for (Map.Entry<String, String> header : request.headers().entrySet()) {
            connection.setRequestProperty(header.getKey(), header.getValue());
        }
        Map<String, List<String>> cookieHeaders = cookies.get(request.uri(), Collections.emptyMap());
        for (Map.Entry<String, List<String>> header : cookieHeaders.entrySet()) {
            connection.setRequestProperty(header.getKey(), join(header.getValue()));
        }
        byte[] body = request.body();
        if (body.length > 0) {
            connection.setDoOutput(true);
            connection.setFixedLengthStreamingMode(body.length);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(body);
            }
        }
        return connection;
    }

    private static boolean isRedirect(int code) {
        return code == 301 || code == 302 || code == 303 || code == 307 || code == 308;
    }

    private static boolean sameOrigin(URI from, URI to) {
        return from.getScheme() != null && from.getScheme().equalsIgnoreCase(to.getScheme())
                && from.getHost() != null && from.getHost().equalsIgnoreCase(to.getHost())
                && effectivePort(from) == effectivePort(to);
    }

    private static int effectivePort(URI uri) {
        if (uri.getPort() != -1) return uri.getPort();
        return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
    }

    private static byte[] readBody(InputStream stream) throws IOException {
        if (stream == null) return new byte[0];
        try (InputStream input = stream; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            return output.toByteArray();
        }
    }

    private static String join(List<String> values) {
        StringBuilder result = new StringBuilder();
        for (String value : values) {
            if (result.length() > 0) result.append("; ");
            result.append(value);
        }
        return result.toString();
    }

    @Override
    public synchronized void clearSession() {
        cookies.getCookieStore().removeAll();
    }

    /** Compact cookie snapshot for restoring an eCampus session after process death. */
    public synchronized String exportCookies() {
        StringBuilder result = new StringBuilder();
        for (HttpCookie cookie : cookies.getCookieStore().getCookies()) {
            if (result.length() > 0) result.append(';');
            result.append(cookie.getName()).append('=').append(cookie.getValue());
        }
        return result.toString();
    }

    public synchronized void importCookies(String header) {
        clearSession();
        if (header == null) return;
        for (String value : header.split(";")) {
            try {
                for (HttpCookie cookie : HttpCookie.parse(value.trim())) {
                    cookie.setDomain("ecampus.ncfu.ru"); cookie.setPath("/");
                    cookies.getCookieStore().add(EcampusApi.BASE_URI, cookie);
                }
            } catch (IllegalArgumentException ignored) { }
        }
    }
}
