package ru.ncfu.campus.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Small strict JSON parser used to keep the first core free of runtime dependencies. */
final class MiniJson {
    private final String source;
    private int index;

    private MiniJson(String source) { this.source = source; }

    static Object parse(String source) throws EcampusException {
        try {
            MiniJson parser = new MiniJson(source);
            Object value = parser.value();
            parser.space();
            if (parser.index != source.length()) parser.fail("Trailing data");
            return value;
        } catch (EcampusException error) {
            throw error;
        } catch (RuntimeException error) {
            throw new EcampusException(EcampusException.Kind.PARSE, "Malformed eCampus JSON", error);
        }
    }

    private Object value() throws EcampusException {
        space();
        if (index >= source.length()) return fail("Expected a value");
        char current = source.charAt(index);
        if (current == '{') return object();
        if (current == '[') return array();
        if (current == '"') return string();
        if (current == 't') return literal("true", Boolean.TRUE);
        if (current == 'f') return literal("false", Boolean.FALSE);
        if (current == 'n') return literal("null", null);
        if (current == '-' || Character.isDigit(current)) return number();
        return fail("Unexpected character");
    }

    private Map<String, Object> object() throws EcampusException {
        expect('{');
        Map<String, Object> result = new LinkedHashMap<>();
        space();
        if (take('}')) return result;
        while (true) {
            space();
            if (index >= source.length() || source.charAt(index) != '"') fail("Expected object key");
            String key = string();
            space();
            expect(':');
            result.put(key, value());
            space();
            if (take('}')) return result;
            expect(',');
        }
    }

    private List<Object> array() throws EcampusException {
        expect('[');
        List<Object> result = new ArrayList<>();
        space();
        if (take(']')) return result;
        while (true) {
            result.add(value());
            space();
            if (take(']')) return result;
            expect(',');
        }
    }

    private String string() throws EcampusException {
        expect('"');
        StringBuilder result = new StringBuilder();
        while (index < source.length()) {
            char current = source.charAt(index++);
            if (current == '"') return result.toString();
            if (current != '\\') {
                if (current < 0x20) fail("Control character in string");
                result.append(current);
                continue;
            }
            if (index >= source.length()) fail("Incomplete escape");
            char escaped = source.charAt(index++);
            switch (escaped) {
                case '"': case '\\': case '/': result.append(escaped); break;
                case 'b': result.append('\b'); break;
                case 'f': result.append('\f'); break;
                case 'n': result.append('\n'); break;
                case 'r': result.append('\r'); break;
                case 't': result.append('\t'); break;
                case 'u':
                    if (index + 4 > source.length()) fail("Incomplete unicode escape");
                    try {
                        result.append((char) Integer.parseInt(source.substring(index, index + 4), 16));
                    } catch (NumberFormatException error) {
                        fail("Invalid unicode escape");
                    }
                    index += 4;
                    break;
                default: fail("Invalid escape");
            }
        }
        return fail("Unterminated string");
    }

    private Number number() throws EcampusException {
        int start = index;
        if (take('-') && index >= source.length()) fail("Incomplete number");
        if (take('0')) {
            // A single leading zero is valid.
        } else {
            digits();
        }
        boolean decimal = false;
        if (take('.')) {
            decimal = true;
            digits();
        }
        if (take('e') || take('E')) {
            decimal = true;
            take('+');
            take('-');
            digits();
        }
        String raw = source.substring(start, index);
        try {
            return decimal ? Double.valueOf(raw) : Long.valueOf(raw);
        } catch (NumberFormatException error) {
            return fail("Invalid number");
        }
    }

    private void digits() throws EcampusException {
        int start = index;
        while (index < source.length() && Character.isDigit(source.charAt(index))) index++;
        if (start == index) fail("Expected digits");
    }

    private Object literal(String literal, Object value) throws EcampusException {
        if (!source.regionMatches(index, literal, 0, literal.length())) return fail("Invalid literal");
        index += literal.length();
        return value;
    }

    private boolean take(char expected) {
        if (index < source.length() && source.charAt(index) == expected) {
            index++;
            return true;
        }
        return false;
    }

    private void expect(char expected) throws EcampusException {
        if (!take(expected)) fail("Expected '" + expected + "'");
    }

    private void space() {
        while (index < source.length() && Character.isWhitespace(source.charAt(index))) index++;
    }

    private <T> T fail(String message) throws EcampusException {
        throw new EcampusException(EcampusException.Kind.PARSE,
                message + " at JSON offset " + index);
    }
}
