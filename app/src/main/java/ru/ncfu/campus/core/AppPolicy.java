package ru.ncfu.campus.core;

import java.net.URI;

/** Pure helpers shared by the Android shell and host-side tests. */
public final class AppPolicy {
    private AppPolicy() {}

    public static boolean isInternalUrl(String value) {
        if (value == null) return false;
        try {
            URI uri = URI.create(value);
            if (!"https".equalsIgnoreCase(uri.getScheme())) return false;
            String host = uri.getHost();
            return "ecampus.ncfu.ru".equalsIgnoreCase(host);
        } catch (IllegalArgumentException error) {
            return false;
        }
    }

    public static String safeFilename(String value) {
        String name = value == null ? "ncfu-download" : value.trim();
        name = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_");
        while (name.startsWith(".")) name = name.substring(1);
        if (name.isEmpty()) name = "ncfu-download";
        return name.length() > 120 ? name.substring(0, 120) : name;
    }
}
