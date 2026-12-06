package ru.ncfu.campus.core;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Restricts the native eCampus session bridge to the official HTTPS origin. */
public final class WebSessionCookies {
    private WebSessionCookies() { }

    public static List<String> assignments(String header) {
        if (header == null || header.trim().isEmpty()) return Collections.emptyList();
        List<String> result = new ArrayList<>();
        for (String raw : header.split(";")) {
            String cookie = raw.trim();
            int separator = cookie.indexOf('=');
            if (separator <= 0 || cookie.substring(0, separator).matches(".*[\\s,].*")) continue;
            result.add(cookie + "; Path=/; Secure");
        }
        return result;
    }

    public static boolean isTrusted(URI uri) {
        return uri != null && "https".equalsIgnoreCase(uri.getScheme())
                && "ecampus.ncfu.ru".equalsIgnoreCase(uri.getHost());
    }
}
