package ru.ncfu.campus.core;

import java.net.URI;
import java.net.URLDecoder;
import java.io.UnsupportedEncodingException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure helpers shared by the Android shell and host-side tests. */
public final class AppPolicy {
    private static final Pattern DISPOSITION_PARAMETER = Pattern.compile(
            "(?:^|;)\\s*([\\w*-]+)\\s*=\\s*(?:\"((?:[^\"\\\\]|\\\\.)*)\"|([^;\"]*))");
    private static final Pattern NON_ASCII_ESCAPE = Pattern.compile("%[89a-fA-F][0-9a-fA-F]");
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
        // Leave room for a provider's conflict suffix and keep the extension intact.
        int dot = name.lastIndexOf('.');
        String extension = dot > 0 && name.substring(dot).matches("\\.[A-Za-z0-9]{1,12}")
                ? name.substring(dot) : "";
        int limit = 240 - extension.length();
        int end = name.length() - extension.length();
        int i = 0, bytes = 0;
        while (i < end) {
            int cp = name.codePointAt(i);
            int width = cp <= 0x7f ? 1 : cp <= 0x7ff ? 2 : cp <= 0xffff ? 3 : 4;
            if (bytes + width > limit) break;
            bytes += width;
            i += Character.charCount(cp);
        }
        return name.substring(0, i) + extension;
    }

    public static String downloadFilename(String disposition, String fallback) {
        String extended = null, basic = null;
        if (disposition != null) {
            Matcher params = DISPOSITION_PARAMETER.matcher(disposition);
            while (params.find()) {
                String value = params.group(2) != null
                        ? params.group(2).replaceAll("\\\\([\"\\\\])", "$1")
                        : params.group(3).trim();
                if (extended == null && "filename*".equalsIgnoreCase(params.group(1))) {
                    String[] parts = value.split("'", 3);
                    if (parts.length == 3 && ("UTF-8".equalsIgnoreCase(parts[0])
                            || "ISO-8859-1".equalsIgnoreCase(parts[0]))) {
                        extended = decodePercent(parts[2], parts[0]);
                    }
                } else if (basic == null && "filename".equalsIgnoreCase(params.group(1))) {
                    // Some eCampus responses percent-encode Cyrillic even in plain filename.
                    String decoded = NON_ASCII_ESCAPE.matcher(value).find()
                            ? decodePercent(value, "UTF-8") : null;
                    basic = decoded != null ? decoded : value;
                }
            }
        }
        String name = usableFilename(extended) ? extended : usableFilename(basic) ? basic : fallback;
        return safeFilename(name);
    }

    private static boolean usableFilename(String name) {
        return name != null && !name.trim().matches("\\.*");
    }

    private static String decodePercent(String value, String charset) {
        try {
            String decoded = URLDecoder.decode(value.replace("+", "%2B"), charset);
            return decoded.indexOf('\ufffd') < 0 ? decoded : null;
        } catch (IllegalArgumentException | UnsupportedEncodingException e) {
            return null;
        }
    }
}
