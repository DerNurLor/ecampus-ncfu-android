package ru.ncfu.campus.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Notifications and the read-only chat records linked by the portal's OpenChat action. */
public final class CampusNotification {
    private static final String[] LIST_KEYS = {"Items", "Messages", "Data", "Result", "rows"};
    private static final Pattern CHAT_ACTION = Pattern.compile("([0-9]{1,19}),\\s*([0-9]{1,19})");
    private static final Pattern SPACES = Pattern.compile("[\\s\\p{Z}]+");

    public final String title, preview, date;
    public final String chatKey, id;
    public final boolean unread;

    private CampusNotification(Map<?, ?> item) {
        Object identifier = item.get("MessageId");
        String rawId = identifier instanceof String || identifier instanceof Long ? identifier.toString() : "";
        if (identifier instanceof Number && !(identifier instanceof Long)) {
            double value = ((Number) identifier).doubleValue();
            if (value >= 0 && value <= 9_007_199_254_740_991L && value == Math.rint(value))
                rawId = Long.toString((long) value);
        }
        id = rawId.matches("[0-9]{1,19}") ? rawId : "";
        unread = item.containsKey("DateOfReading") && item.get("DateOfReading") == null;
        title = text(item, "Title", "Subject", "Header", "Name");
        preview = text(item, "Message", "Text", "Body", "Description");
        date = text(item, "DateOfCreation", "Date", "Created", "CreateDate", "CreatedAt");
        Matcher action = CHAT_ACTION.matcher(text(item, "ActionData"));
        chatKey = "OpenChat".equalsIgnoreCase(text(item, "ActionType")) && action.matches()
                ? action.group(1) + "," + action.group(2) : "";
    }

    static List<CampusNotification> parse(String json) throws EcampusException {
        List<?> items = findList(MiniJson.parse(json));
        if (items == null) throw new EcampusException(EcampusException.Kind.PARSE,
                "eCampus returned an unexpected notifications response");
        List<CampusNotification> notices = new ArrayList<>();
        for (Object item : items) {
            if (item instanceof Map) notices.add(new CampusNotification((Map<?, ?>) item));
        }
        return notices;
    }

    private static List<?> findList(Object value) {
        if (value instanceof List) return (List<?>) value;
        if (value instanceof Map) {
            for (String key : LIST_KEYS) {
                List<?> items = findList(((Map<?, ?>) value).get(key));
                if (items != null) return items;
            }
        }
        return null;
    }

    public static final class ChatMessage {
        final String body, sentAt;

        private ChatMessage(String body, String sentAt) {
            this.body = body;
            this.sentAt = sentAt;
        }

        static List<ChatMessage> parse(String json) throws EcampusException {
            Object root = MiniJson.parse(json);
            Object items = root instanceof Map ? ((Map<?, ?>) root).get("Messages") : null;
            if (!(items instanceof List)) throw new EcampusException(EcampusException.Kind.PARSE,
                    "eCampus returned an unexpected notification chat response");
            List<ChatMessage> messages = new ArrayList<>();
            for (Object item : (List<?>) items) {
                if (!(item instanceof Map)) continue;
                Map<?, ?> entry = (Map<?, ?>) item;
                String body = text(entry, "MessageContent");
                if (!body.isEmpty()) messages.add(new ChatMessage(body, text(entry, "DateOfSend")));
            }
            return messages;
        }
    }

    /** The preview may begin with “Author: ”. Never substitute an unrelated chat reply. */
    public String fullMessage(String plainPreview, List<ChatMessage> messages) {
        String prefix = normalize(plainPreview);
        int separator = prefix.indexOf(": ");
        String author = separator > 0 && separator < 120 ? prefix.substring(0, separator + 2) : "";
        String snippet = removeEllipsis(prefix);
        String withoutAuthor = author.isEmpty() ? "" : removeEllipsis(prefix.substring(author.length()));
        String result = "", timedResult = "";
        int matches = 0, timedMatches = 0;
        for (ChatMessage candidate : messages) {
            String body = normalize(candidate.body);
            String candidateText;
            if (!snippet.isEmpty() && body.startsWith(snippet)) {
                candidateText = candidate.body;
            } else if (!withoutAuthor.isEmpty() && body.startsWith(withoutAuthor)) {
                candidateText = author + candidate.body;
            } else {
                continue;
            }
            result = candidateText;
            matches++;
            if (sameSecond(date, candidate.sentAt)) {
                timedResult = candidateText;
                timedMatches++;
            }
        }
        if (matches == 1) return result;
        if (timedMatches == 1) return timedResult;
        return "";
    }

    private static String normalize(String text) {
        return SPACES.matcher(text).replaceAll(" ").trim();
    }

    private static String removeEllipsis(String text) {
        return text.replaceFirst("(?:\\.\\.\\.|…)$", "").trim();
    }

    private static boolean sameSecond(String a, String b) {
        // The server timestamps notification creation and chat send separately (ISO date/time).
        return a.length() >= 19 && b.length() >= 19 && a.regionMatches(0, b, 0, 19);
    }

    private static String text(Map<?, ?> item, String... keys) {
        for (String key : keys) {
            Object value = item.get(key);
            if (value instanceof String && !((String) value).trim().isEmpty())
                return ((String) value).trim();
        }
        return "";
    }
}
