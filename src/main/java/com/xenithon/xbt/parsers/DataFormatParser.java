package com.xenithon.xbt.parsers;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

public final class DataFormatParser {
    private DataFormatParser() {
    }

    public static Map<String, Object> parseJsonObject(String text) {
        Object value = new JsonParser(text).parse();
        if (!(value instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("JSON root is not an object");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> result = (Map<String, Object>) map;
        return result;
    }

    public static List<Object> parseJsonArray(String text) {
        Object value = new JsonParser(text).parse();
        if (!(value instanceof List<?> list)) {
            throw new IllegalArgumentException("JSON root is not an array");
        }
        @SuppressWarnings("unchecked")
        List<Object> result = (List<Object>) list;
        return result;
    }

    public static Map<String, String> parseToml(String text) {
        Map<String, String> values = new LinkedHashMap<>();
        String section = "";
        for (String raw : text.split("\\R")) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (line.startsWith("[") && line.endsWith("]")) {
                section = line.substring(1, line.length() - 1);
            } else {
                int equals = line.indexOf('=');
                if (equals > 0) {
                    String key = section.isEmpty() ? line.substring(0, equals).trim()
                        : section + "." + line.substring(0, equals).trim();
                    values.put(key, line.substring(equals + 1).trim().replace("\"", ""));
                }
            }
        }
        return values;
    }

    public static String parseNbt(byte[] data) throws IOException {
        try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(data))) {
            return new String(gzip.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    public static Object parse(Path path) throws IOException {
        String name = path.getFileName().toString().toLowerCase();
        String text = Files.readString(path, StandardCharsets.UTF_8);
        if (name.endsWith(".json") || name.endsWith(".json5")) {
            return new JsonParser(text).parse();
        }
        if (name.endsWith(".toml")) {
            return parseToml(text);
        }
        return text;
    }

    private static final class JsonParser {
        private final String text;
        private int index;

        private JsonParser(String text) {
            this.text = text;
        }

        private Object parse() {
            skipWhitespace();
            Object value = parseValue();
            skipWhitespace();
            if (index != text.length()) {
                throw new IllegalArgumentException("Unexpected JSON text at " + index);
            }
            return value;
        }

        private Object parseValue() {
            skipWhitespace();
            if (index >= text.length()) {
                throw new IllegalArgumentException("Unexpected end of JSON");
            }
            char current = text.charAt(index);
            if (current == '{') {
                return parseObject();
            }
            if (current == '[') {
                return parseArray();
            }
            if (current == '"') {
                return parseString();
            }
            if (current == 't') {
                consume("true");
                return true;
            }
            if (current == 'f') {
                consume("false");
                return false;
            }
            if (current == 'n') {
                consume("null");
                return null;
            }
            return parseNumber();
        }

        private Map<String, Object> parseObject() {
            expect('{');
            Map<String, Object> result = new LinkedHashMap<>();
            skipWhitespace();
            if (consumeIf('}')) {
                return result;
            }
            while (true) {
                String key = parseString();
                expect(':');
                result.put(key, parseValue());
                skipWhitespace();
                if (consumeIf('}')) {
                    return result;
                }
                expect(',');
            }
        }

        private List<Object> parseArray() {
            expect('[');
            List<Object> result = new ArrayList<>();
            skipWhitespace();
            if (consumeIf(']')) {
                return result;
            }
            while (true) {
                result.add(parseValue());
                skipWhitespace();
                if (consumeIf(']')) {
                    return result;
                }
                expect(',');
            }
        }

        private String parseString() {
            expect('"');
            StringBuilder result = new StringBuilder();
            while (index < text.length()) {
                char current = text.charAt(index++);
                if (current == '"') {
                    return result.toString();
                }
                if (current == '\\') {
                    if (index >= text.length()) {
                        throw new IllegalArgumentException("Incomplete JSON escape");
                    }
                    char escaped = text.charAt(index++);
                    result.append(switch (escaped) {
                        case '"' -> '"';
                        case '\\' -> '\\';
                        case '/' -> '/';
                        case 'b' -> '\b';
                        case 'f' -> '\f';
                        case 'n' -> '\n';
                        case 'r' -> '\r';
                        case 't' -> '\t';
                        default -> throw new IllegalArgumentException("Invalid JSON escape");
                    });
                } else {
                    result.append(current);
                }
            }
            throw new IllegalArgumentException("Unterminated JSON string");
        }

        private Number parseNumber() {
            int start = index;
            while (index < text.length() && "-+0123456789.eE".indexOf(text.charAt(index)) >= 0) {
                index++;
            }
            String number = text.substring(start, index);
            try {
                return number.contains(".") || number.contains("e") || number.contains("E")
                    ? Double.parseDouble(number) : Long.parseLong(number);
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException("Invalid JSON number " + number, exception);
            }
        }

        private void consume(String expected) {
            if (!text.startsWith(expected, index)) {
                throw new IllegalArgumentException("Expected " + expected);
            }
            index += expected.length();
        }

        private boolean consumeIf(char expected) {
            if (index < text.length() && text.charAt(index) == expected) {
                index++;
                return true;
            }
            return false;
        }

        private void expect(char expected) {
            skipWhitespace();
            if (!consumeIf(expected)) {
                throw new IllegalArgumentException("Expected " + expected + " at " + index);
            }
        }

        private void skipWhitespace() {
            while (index < text.length() && Character.isWhitespace(text.charAt(index))) {
                index++;
            }
        }
    }
}
