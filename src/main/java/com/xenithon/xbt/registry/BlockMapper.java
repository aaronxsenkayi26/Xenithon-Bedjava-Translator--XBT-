package com.xenithon.xbt.registry;

import com.xenithon.xbt.parsers.DataFormatParser;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class BlockMapper {
    private final Map<String, Integer> mappings = new ConcurrentHashMap<>();

    public void load(Path path) throws IOException {
        Map<String, Object> values = DataFormatParser.parseJsonObject(
            java.nio.file.Files.readString(path));
        values.forEach((key, value) -> mappings.put(key, ((Number) value).intValue()));
    }

    public int resolve(String javaBlockId) {
        Integer value = mappings.get(javaBlockId);
        return value == null ? 1 : value;
    }

    public int size() {
        return mappings.size();
    }
}
