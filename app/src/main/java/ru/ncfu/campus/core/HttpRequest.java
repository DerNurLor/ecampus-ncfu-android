package ru.ncfu.campus.core;

import java.net.URI;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class HttpRequest {
    private final String method;
    private final URI uri;
    private final Map<String, String> headers;
    private final byte[] body;
    private final boolean retryable;

    public HttpRequest(String method, URI uri, Map<String, String> headers, byte[] body) {
        this(method, uri, headers, body, "GET".equalsIgnoreCase(method));
    }

    public HttpRequest(String method, URI uri, Map<String, String> headers, byte[] body, boolean retryable) {
        this.method = method;
        this.uri = uri;
        this.headers = Collections.unmodifiableMap(new LinkedHashMap<>(headers));
        this.body = body == null ? new byte[0] : body.clone();
        this.retryable = retryable;
    }

    public String method() { return method; }
    public URI uri() { return uri; }
    public Map<String, String> headers() { return headers; }
    public byte[] body() { return body.clone(); }
    public boolean retryable() { return retryable; }
}
