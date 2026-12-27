package com.xenithon.xbt.registry;

import com.xenithon.xbt.parsers.DataFormatParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ItemMapper {
    private final Map<String, String> mappings = new ConcurrentHashMap<>();

    public void load(Path path) throws IOException {
        Map<String, Object> values = DataFormatParser.parseJsonObject(Files.readString(path));
        values.forEach((key, value) -> mappings.put(key, String.valueOf(value)));
    }

    public String resolve(String javaItemId) {
        return mappings.getOrDefault(javaItemId, "minecraft:barrier");
    }

    public int size() {
        return mappings.size();
    }
}
