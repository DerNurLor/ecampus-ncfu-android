package ru.ncfu.campus.core;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class HttpResponse {
    private final int statusCode;
    private final URI finalUri;
    private final Map<String, List<String>> headers;
    private final byte[] body;

    public HttpResponse(int statusCode, URI finalUri, Map<String, List<String>> headers, byte[] body) {
        this.statusCode = statusCode;
        this.finalUri = finalUri;
        this.headers = headers == null ? Collections.emptyMap() : Collections.unmodifiableMap(headers);
        this.body = body == null ? new byte[0] : body.clone();
    }

    public int statusCode() { return statusCode; }
    public URI finalUri() { return finalUri; }
    public Map<String, List<String>> headers() { return headers; }
    public byte[] body() { return body.clone(); }
    public String bodyUtf8() { return new String(body, StandardCharsets.UTF_8); }

    public String firstHeader(String name) {
        for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
            if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(name)
                    && entry.getValue() != null && !entry.getValue().isEmpty()) {
                return entry.getValue().get(0);
            }
        }
        return null;
    }
}
