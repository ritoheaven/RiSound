package com.risound.extension.network.search;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A minimal recursive-descent JSON object/array parser sufficient for player_configs.json's
 * shape (nested objects, arrays of strings, string/number/boolean/null leaves). Avoids pulling
 * in a JSON dependency for this single call site.
 */
final class SimpleJsonParser {
    /** The table is a few levels deep; a hostile answer must not exhaust the stack of the lookup thread. */
    private static final int MAX_DEPTH = 64;

    private final String s;
    private int pos;
    private int depth;

    SimpleJsonParser(String s) {
        this.s = s;
    }

    Object parse() throws IOException {
        skipWhitespace();
        return parseValue();
    }

    private Object parseValue() throws IOException {
        skipWhitespace();
        if (pos >= s.length()) {
            throw new IOException("Unexpected end of JSON");
        }
        char c = s.charAt(pos);
        if (c == '{') {
            return parseObject();
        } else if (c == '[') {
            return parseArray();
        } else if (c == '"') {
            return parseString();
        } else if (c == 'n' && s.startsWith("null", pos)) {
            pos += 4;
            return null;
        } else if (c == 't' && s.startsWith("true", pos)) {
            pos += 4;
            return Boolean.TRUE;
        } else if (c == 'f' && s.startsWith("false", pos)) {
            pos += 5;
            return Boolean.FALSE;
        } else {
            return parseNumber();
        }
    }

    private Map<String, Object> parseObject() throws IOException {
        enter();
        try {
            Map<String, Object> map = new HashMap<>();
            pos++; // '{'
            skipWhitespace();
            if (pos < s.length() && s.charAt(pos) == '}') {
                pos++;
                return map;
            }
            while (true) {
                skipWhitespace();
                String key = parseString();
                skipWhitespace();
                if (pos >= s.length() || s.charAt(pos) != ':') {
                    throw new IOException("Expected ':' in JSON object");
                }
                pos++;
                Object value = parseValue();
                map.put(key, value);
                skipWhitespace();
                if (pos >= s.length()) {
                    throw new IOException("Unterminated JSON object");
                }
                char c = s.charAt(pos);
                if (c == ',') {
                    pos++;
                } else if (c == '}') {
                    pos++;
                    break;
                } else {
                    throw new IOException("Malformed JSON object");
                }
            }
            return map;
        } finally {
            depth--;
        }
    }

    private List<Object> parseArray() throws IOException {
        enter();
        try {
            List<Object> list = new ArrayList<>();
            pos++; // '['
            skipWhitespace();
            if (pos < s.length() && s.charAt(pos) == ']') {
                pos++;
                return list;
            }
            while (true) {
                list.add(parseValue());
                skipWhitespace();
                if (pos >= s.length()) {
                    throw new IOException("Unterminated JSON array");
                }
                char c = s.charAt(pos);
                if (c == ',') {
                    pos++;
                } else if (c == ']') {
                    pos++;
                    break;
                } else {
                    throw new IOException("Malformed JSON array");
                }
            }
            return list;
        } finally {
            depth--;
        }
    }

    private void enter() throws IOException {
        if (depth >= MAX_DEPTH) throw new IOException("JSON nested deeper than " + MAX_DEPTH);
        depth++;
    }

    private String parseString() throws IOException {
        if (pos >= s.length() || s.charAt(pos) != '"') {
            throw new IOException("Expected string in JSON");
        }
        pos++;
        StringBuilder sb = new StringBuilder();
        while (pos < s.length()) {
            char c = s.charAt(pos++);
            if (c == '"') {
                return sb.toString();
            }
            if (c == '\\') {
                if (pos >= s.length()) {
                    break;
                }
                char esc = s.charAt(pos++);
                switch (esc) {
                    case '"':
                        sb.append('"');
                        break;
                    case '\\':
                        sb.append('\\');
                        break;
                    case '/':
                        sb.append('/');
                        break;
                    case 'n':
                        sb.append('\n');
                        break;
                    case 'r':
                        sb.append('\r');
                        break;
                    case 't':
                        sb.append('\t');
                        break;
                    case 'b':
                        sb.append('\b');
                        break;
                    case 'f':
                        sb.append('\f');
                        break;
                    case 'u':
                        if (pos + 4 > s.length()) {
                            throw new IOException("Truncated unicode escape in JSON string");
                        }
                        int code = 0;
                        for (int i = 0; i < 4; i++) {
                            int digit = Character.digit(s.charAt(pos + i), 16);
                            if (digit < 0) throw new IOException("Invalid unicode escape in JSON string");
                            code = code * 16 + digit;
                        }
                        pos += 4;
                        sb.append((char) code);
                        break;
                    default:
                        sb.append(esc);
                }
            } else {
                sb.append(c);
            }
        }
        throw new IOException("Unterminated JSON string");
    }

    private Number parseNumber() throws IOException {
        int start = pos;
        while (pos < s.length() && (Character.isDigit(s.charAt(pos)) || "+-.eE".indexOf(s.charAt(pos)) >= 0)) {
            pos++;
        }
        String numStr = s.substring(start, pos);
        try {
            if (numStr.contains(".") || numStr.contains("e") || numStr.contains("E")) {
                return Double.parseDouble(numStr);
            }
            return Long.parseLong(numStr);
        } catch (NumberFormatException ex) {
            throw new IOException("Malformed JSON number: \"" + numStr + "\"", ex);
        }
    }

    private void skipWhitespace() {
        while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) {
            pos++;
        }
    }
}
