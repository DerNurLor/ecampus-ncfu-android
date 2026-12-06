package ru.ncfu.campus.core;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

public final class HtmlPayloadParser {
    private static final Pattern CSRF_INPUT = Pattern.compile(
            "<input\\b(?=[^>]*\\bname\\s*=\\s*['\"]__RequestVerificationToken['\"])(?=[^>]*\\bvalue\\s*=\\s*(['\"])(.*?)\\1)[^>]*>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern LOGIN_ERROR = Pattern.compile(
            "validation-summary-errors[\\s\\S]*?<li[^>]*>([\\s\\S]*?)</li>",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern FORM_GROUP = Pattern.compile(
            "<[^>]+class\\s*=\\s*['\"][^'\"]*form-group[^'\"]*['\"][^>]*>([\\s\\S]*?)</(?:div|section)>",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern JSON_PARSE_STRING = Pattern.compile(
            "JSON\\.parse\\(\"((?:\\\\.|[^\"\\\\])*)\"\\)");

    private HtmlPayloadParser() {}

    public static String csrfToken(String html) throws EcampusException {
        Matcher matcher = CSRF_INPUT.matcher(html);
        if (!matcher.find()) {
            throw new EcampusException(EcampusException.Kind.PARSE,
                    "eCampus login page did not contain an anti-forgery token");
        }
        return decodeEntities(matcher.group(2).trim());
    }

    public static String loginError(String html) {
        Matcher matcher = LOGIN_ERROR.matcher(html);
        if (!matcher.find()) return "eCampus rejected the credentials or CAPTCHA";
        return decodeEntities(matcher.group(1).replaceAll("<[^>]+>", " "))
                .replaceAll("\\s+", " ").trim();
    }

    /** Extract the same-origin avatar URL emitted in the authenticated page header. */
    public static String userPicturePath(String html) {
        Matcher image = Pattern.compile("<img\\b[^>]*\\bsrc\\s*=\\s*(['\"])([^'\"]*/account/userpic\\?[^'\"]*)\\1[^>]*>",
                Pattern.CASE_INSENSITIVE).matcher(html == null ? "" : html);
        if (!image.find()) return "";
        String path = decodeEntities(image.group(2).trim());
        try {
            java.net.URI uri = java.net.URI.create(path);
            if (uri.isAbsolute() && !("https".equalsIgnoreCase(uri.getScheme())
                    && "ecampus.ncfu.ru".equalsIgnoreCase(uri.getHost()))) return "";
            return path;
        } catch (IllegalArgumentException ignored) {
            return "";
        }
    }

    /** Matches the legacy client's DomainAccountInfo username normalization. */
    public static String domainUsername(String html) {
        Matcher groups = FORM_GROUP.matcher(html == null ? "" : html);
        while (groups.find()) {
            String block = groups.group(1);
            String text = plainText(block);
            if (text.toLowerCase(java.util.Locale.ROOT).contains("имя пользователя")) {
                Matcher value = Pattern.compile("<(?:b|[^>]+class=['\"][^'\"]*form-control-static[^'\"]*['\"])[^>]*>([\\s\\S]*?)</[^>]+>",
                        Pattern.CASE_INSENSITIVE).matcher(block);
                return value.find() ? plainText(value.group(1)) : "";
            }
        }
        return "";
    }

    /** Normalize the string/dictionary/plain-text variants returned by GetDomenP. */
    public static String domainPassword(String payload) throws EcampusException {
        String value = payload == null ? "" : payload.trim();
        if (value.startsWith("{")) {
            Object parsed = MiniJson.parse(value);
            if (parsed instanceof java.util.Map) {
                java.util.Map<?, ?> object = (java.util.Map<?, ?>) parsed;
                Object candidate = object.get("password");
                if (candidate == null) candidate = object.get("Password");
                if (candidate == null) candidate = object.get("value");
                value = candidate == null ? "" : String.valueOf(candidate);
            }
        } else if (value.startsWith("\"") && value.endsWith("\"") && value.length() >= 2) {
            Object parsed = MiniJson.parse(value);
            value = parsed == null ? "" : String.valueOf(parsed);
        }
        value = value.trim();
        if (value.isEmpty()) {
            throw new EcampusException(EcampusException.Kind.PARSE,
                    "eCampus did not return a new domain password");
        }
        return value;
    }

    public static List<ProfileEducation> profileEducations(String html) {
        List<String> blocks = classBlocks(html, "education-details");
        List<ProfileEducation> result = new ArrayList<>();
        for (String block : blocks) {
            String fullName = "", specialty = "", entranceYear = "", course = "", studyPeriod = "";
            String studyForm = "", educationLevel = "", institute = "", department = "";
            String adviser = "", graduateWork = "";
            for (String row : classBlocks(block, "row field")) {
                String label = classText(row, "field-label").toLowerCase(java.util.Locale.ROOT);
                String value = fieldValue(row);
                if (label.contains("фамилия")) fullName = value;
                else if (label.contains("направление")) specialty = value;
                else if (label.contains("год поступления")) entranceYear = value;
                else if (label.contains("год обучения")) course = value;
                else if (label.contains("срок обучения")) studyPeriod = value;
                else if (label.contains("форма обучения")) studyForm = value;
                else if (label.contains("уровень образования")) educationLevel = value;
                else if (label.contains("институт")) institute = value;
                else if (label.contains("кафедра")) department = value;
                else if (label.contains("научный руководитель")) adviser = value;
                else if (label.contains("тема выпускной")) graduateWork = value;
            }
            if (!(fullName + specialty + entranceYear + course + studyPeriod + studyForm
                    + educationLevel + institute + department + adviser + graduateWork).isEmpty()) {
                result.add(new ProfileEducation(fullName, specialty, entranceYear, course,
                        studyPeriod, studyForm, educationLevel, institute, department, adviser, graduateWork));
            }
        }
        // The portal also renders a compact profile made only from common-pill cards.
        // Keep the same fallback as the proven backend instead of treating it as empty.
        if (result.isEmpty()) {
            for (String pill : classBlocks(html, "common-pill")) {
                String specialty = classText(pill, "pill-label");
                String code = firstTagText(pill, "small");
                if (!code.isEmpty() && specialty.startsWith(code)) specialty = specialty.substring(code.length()).trim();
                String year = classText(pill, "bottom-left");
                String level = classText(pill, "bottom-right");
                if (!(specialty + code + year + level).isEmpty()) {
                    result.add(new ProfileEducation("", !specialty.isEmpty() ? specialty : code,
                            year, "", "", "", level, "", "", "", ""));
                }
            }
        }
        return result;
    }

    public static CourseResources courseResources(String html) {
        List<List<String>> grades = new ArrayList<>();
        Matcher rows = Pattern.compile("<tr\\b[^>]*>([\\s\\S]*?)</tr>", Pattern.CASE_INSENSITIVE).matcher(html);
        while (rows.find()) {
            Matcher cells = Pattern.compile("<td\\b[^>]*>([\\s\\S]*?)</td>", Pattern.CASE_INSENSITIVE).matcher(rows.group(1));
            List<String> row = new ArrayList<>();
            while (cells.find()) row.add(plainText(cells.group(1)));
            if (!row.isEmpty()) grades.add(row);
        }
        List<CourseResources.Link> files = new ArrayList<>(), links = new ArrayList<>();
        Matcher anchors = Pattern.compile("<a\\b[^>]*href\\s*=\\s*(['\"])(.*?)\\1[^>]*>([\\s\\S]*?)</a>",
                Pattern.CASE_INSENSITIVE).matcher(html);
        while (anchors.find()) {
            String href = decodeEntities(anchors.group(2).trim());
            String name = plainText(anchors.group(3));
            String lower = href.toLowerCase(java.util.Locale.ROOT);
            if (lower.matches(".*\\.(pdf|doc|docx|xlsx|ppt|pptx|zip|rar)(?:[?#].*)?$")) {
                files.add(new CourseResources.Link(name, absoluteEcampusUrl(href)));
            } else if ((lower.startsWith("https://") || lower.startsWith("http://"))
                    && !isEcampusUrl(href)) {
                links.add(new CourseResources.Link(name, href));
            }
        }
        return new CourseResources(grades, files, links);
    }

    public static PaymentSnapshot payments(String html) {
        List<PaymentSnapshot.Item> items = new ArrayList<>();
        Pattern debtStart = Pattern.compile("<div\\b[^>]*class=['\"][^'\"]*row[^'\"]*field[^'\"]*['\"][^>]*>[\\s\\S]*?название задолженности[\\s\\S]*?</div>",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        Matcher starts = debtStart.matcher(html);
        List<Integer> positions = new ArrayList<>();
        while (starts.find()) positions.add(starts.start());
        for (int index = 0; index < positions.size(); index++) {
            int end = index + 1 < positions.size() ? positions.get(index + 1) : html.length();
            String block = html.substring(positions.get(index), end);
            int separator = block.toLowerCase(java.util.Locale.ROOT).indexOf("<hr");
            if (separator >= 0) block = block.substring(0, separator);
            Map<String, String> fields = paymentFields(block);
            PaymentLinks linked = paymentLinks(block);
            String title = fields.containsKey("Название задолженности")
                    ? fields.get("Название задолженности") : "Задолженность";
            String amount = fields.containsKey("Сумма в рублях") ? fields.get("Сумма в рублях") : "";
            items.add(new PaymentSnapshot.Item(String.valueOf(index), title, amount, fields,
                    linked.detailPath, linked.documents));
        }

        if (items.isEmpty()) {
            Matcher tables = Pattern.compile("<table\\b[^>]*>([\\s\\S]*?)</table>", Pattern.CASE_INSENSITIVE).matcher(html);
            int tableIndex = 0;
            while (tables.find()) {
                String table = tables.group(1);
                List<String> headers = tagTexts(table, "th");
                Matcher rows = Pattern.compile("<tr\\b[^>]*>([\\s\\S]*?)</tr>", Pattern.CASE_INSENSITIVE).matcher(table);
                int rowIndex = 0;
                while (rows.find()) {
                    String rowHtml = rows.group(1);
                    List<String> cells = tagTexts(rowHtml, "td");
                    if (cells.isEmpty()) continue;
                    Map<String, String> fields = new LinkedHashMap<>();
                    for (int i = 0; i < cells.size(); i++) fields.put(i < headers.size() && !headers.get(i).isEmpty()
                            ? headers.get(i) : "Поле " + (i + 1), cells.get(i));
                    PaymentLinks linked = paymentLinks(rowHtml);
                    items.add(new PaymentSnapshot.Item(tableIndex + "-" + rowIndex++, cells.get(0), "",
                            fields, linked.detailPath, linked.documents));
                }
                tableIndex++;
            }
        }
        PaymentLinks page = paymentLinks(html);
        List<PaymentSnapshot.Document> unassigned = new ArrayList<>();
        for (PaymentSnapshot.Document document : page.documents) {
            boolean assigned = false;
            for (PaymentSnapshot.Item item : items) for (PaymentSnapshot.Document own : item.documents())
                if (own.path().equals(document.path())) assigned = true;
            if (!assigned) unassigned.add(document);
        }
        String notice = classText(html, "alert-warning");
        return new PaymentSnapshot(items, unassigned, page.detailPath, notice);
    }

    private static Map<String, String> paymentFields(String html) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (String row : classBlocks(html, "row field")) {
            String label = classText(row, "field-label").replaceFirst(":$", "");
            String value = classText(row, "value");
            if (!label.isEmpty()) fields.put(label, value);
        }
        return fields;
    }

    private static final class PaymentLinks {
        String detailPath;
        final List<PaymentSnapshot.Document> documents = new ArrayList<>();
    }

    private static PaymentLinks paymentLinks(String html) {
        PaymentLinks result = new PaymentLinks();
        Matcher anchors = Pattern.compile("<a\\b[^>]*href\\s*=\\s*(['\"])(.*?)\\1[^>]*>([\\s\\S]*?)</a>", Pattern.CASE_INSENSITIVE).matcher(html);
        while (anchors.find()) {
            String href = decodeEntities(anchors.group(2).trim());
            String path = paymentPath(href);
            if (path == null) continue;
            String label = plainText(anchors.group(3));
            if (label.isEmpty()) label = "Документ";
            String low = (path + " " + label).toLowerCase(java.util.Locale.ROOT);
            if (low.matches(".*(download|document|attachment|file|\\.pdf|\\.doc|\\.xls|скач).*"))
                result.documents.add(new PaymentSnapshot.Document(label, path));
            else if (!path.equalsIgnoreCase("/payment") && result.detailPath == null) result.detailPath = path;
        }
        return result;
    }

    private static String paymentPath(String href) {
        try {
            java.net.URI uri = java.net.URI.create(href);
            if (uri.isAbsolute() && !isEcampusUrl(href)) return null;
            String path = uri.getPath();
            if (path == null || !path.toLowerCase(java.util.Locale.ROOT).startsWith("/payment")) return null;
            return path + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
        } catch (IllegalArgumentException ignored) { return null; }
    }

    private static List<String> tagTexts(String html, String tag) {
        List<String> result = new ArrayList<>();
        Matcher matcher = Pattern.compile("<" + tag + "\\b[^>]*>([\\s\\S]*?)</" + tag + ">", Pattern.CASE_INSENSITIVE).matcher(html);
        while (matcher.find()) result.add(plainText(matcher.group(1)));
        return result;
    }

    /** Extracts a JSON object assigned in JavaScript without being fooled by nested braces. */
    public static String assignedJsonObject(String source, String variable) throws EcampusException {
        Pattern assignment = Pattern.compile(
                "(?:var\\s+)?" + Pattern.quote(variable) + "\\s*=\\s*",
                Pattern.CASE_INSENSITIVE);
        Matcher matcher = assignment.matcher(source);
        while (matcher.find()) {
            int start = skipWhitespace(source, matcher.end());
            if (start < source.length() && source.charAt(start) == '{') {
                return balancedObject(source, start);
            }
        }
        throw new EcampusException(EcampusException.Kind.PARSE,
                "eCampus page did not contain " + variable);
    }

    /** Mirrors the portal workaround used by the legacy gradebook parser. */
    public static String normalizeEmbeddedJson(String source) throws EcampusException {
        Matcher matcher = JSON_PARSE_STRING.matcher(source);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            Object decoded = MiniJson.parse("\"" + matcher.group(1) + "\"");
            String replacement = decoded == null ? "null" : String.valueOf(decoded);
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private static String balancedObject(String source, int start) throws EcampusException {
        int depth = 0;
        boolean inString = false;
        boolean escaped = false;
        char quote = 0;
        for (int i = start; i < source.length(); i++) {
            char current = source.charAt(i);
            if (inString) {
                if (escaped) escaped = false;
                else if (current == '\\') escaped = true;
                else if (current == quote) inString = false;
                continue;
            }
            if (current == '"' || current == '\'') {
                inString = true;
                quote = current;
            } else if (current == '{') {
                depth++;
            } else if (current == '}') {
                depth--;
                if (depth == 0) return source.substring(start, i + 1);
            }
        }
        throw new EcampusException(EcampusException.Kind.PARSE,
                "eCampus embedded JSON object was incomplete");
    }

    private static int skipWhitespace(String value, int index) {
        while (index < value.length() && Character.isWhitespace(value.charAt(index))) index++;
        return index;
    }

    private static String decodeEntities(String value) {
        return value.replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&amp;", "&");
    }

    private static String plainText(String html) {
        return decodeEntities(html.replaceAll("<[^>]+>", " "))
                .replace("&nbsp;", " ").replaceAll("\\s+", " ").trim();
    }

    private static List<String> classBlocks(String html, String requiredClasses) {
        String lookahead = java.util.Arrays.stream(requiredClasses.split(" "))
                .map(value -> "(?=[^>]*\\b" + Pattern.quote(value) + "\\b)")
                .reduce("", String::concat);
        Pattern start = Pattern.compile("<div\\b" + lookahead + "[^>]*>", Pattern.CASE_INSENSITIVE);
        Matcher matcher = start.matcher(html == null ? "" : html);
        List<Integer> starts = new ArrayList<>();
        while (matcher.find()) starts.add(matcher.start());
        List<String> result = new ArrayList<>();
        for (int i = 0; i < starts.size(); i++) {
            int end = i + 1 < starts.size() ? starts.get(i + 1) : html.length();
            result.add(html.substring(starts.get(i), end));
        }
        return result;
    }

    private static String classText(String html, String className) {
        Pattern element = Pattern.compile("<([a-zA-Z][\\w:-]*)\\b[^>]*class=['\"][^'\"]*\\b"
                + Pattern.quote(className) + "\\b[^'\"]*['\"][^>]*>([\\s\\S]*?)</\\1\\s*>",
                Pattern.CASE_INSENSITIVE);
        Matcher matcher = element.matcher(html);
        return matcher.find() ? plainText(matcher.group(2)) : "";
    }

    private static String fieldValue(String row) {
        String value = classText(row, "value");
        if (isMeaningful(value)) return value;
        Matcher input = Pattern.compile("<input\\b[^>]*\\bvalue=['\"]([^'\"]*)['\"][^>]*>",
                Pattern.CASE_INSENSITIVE).matcher(row);
        while (input.find()) {
            String candidate = decodeEntities(input.group(1)).trim();
            if (isMeaningful(candidate)) return candidate;
        }
        Matcher textarea = Pattern.compile("<textarea\\b[^>]*>([\\s\\S]*?)</textarea>",
                Pattern.CASE_INSENSITIVE).matcher(row);
        if (textarea.find()) return plainText(textarea.group(1));
        Matcher option = Pattern.compile("<option\\b[^>]*selected[^>]*>([\\s\\S]*?)</option>",
                Pattern.CASE_INSENSITIVE).matcher(row);
        return option.find() ? plainText(option.group(1)) : value;
    }

    private static boolean isMeaningful(String value) {
        return value != null && value.matches(".*[\\p{L}\\p{N}].*");
    }

    private static String firstTagText(String html,String tag) {
        Matcher matcher=Pattern.compile("<"+Pattern.quote(tag)+"\\b[^>]*>([\\s\\S]*?)</"+Pattern.quote(tag)+">",Pattern.CASE_INSENSITIVE).matcher(html);
        return matcher.find()?plainText(matcher.group(1)):"";
    }

    private static String absoluteEcampusUrl(String value) {
        try { return EcampusApi.BASE_URI.resolve(value).toString(); }
        catch (IllegalArgumentException ignored) { return value; }
    }

    private static boolean isEcampusUrl(String value) {
        try {
            java.net.URI uri = java.net.URI.create(value);
            return "ecampus.ncfu.ru".equalsIgnoreCase(uri.getHost());
        } catch (IllegalArgumentException ignored) { return false; }
    }
}
