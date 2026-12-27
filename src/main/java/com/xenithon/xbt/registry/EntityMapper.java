package com.xenithon.xbt.registry;

import com.xenithon.xbt.parsers.DataFormatParser;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class EntityMapper {
    private final Map<String, String> mappings = new ConcurrentHashMap<>();

    public void load(Path path) throws IOException {
        Map<String, Object> values = DataFormatParser.parseJsonObject(Files.readString(path));
        values.forEach((key, value) -> mappings.put(key, String.valueOf(value)));
    }

    public void loadResource(String resource) throws IOException {
        try (InputStream input = EntityMapper.class.getResourceAsStream(resource)) {
            if (input == null) {
                throw new IOException("Missing mapping resource " + resource);
            }
            Map<String, Object> values = DataFormatParser.parseJsonObject(
                new String(input.readAllBytes(), StandardCharsets.UTF_8));
            values.forEach((key, value) -> mappings.put(key, String.valueOf(value)));
        }
    }

    public String resolve(String javaEntityId) {
        return mappings.getOrDefault(javaEntityId, "minecraft:armor_stand");
    }

    public int size() {
        return mappings.size();
    }
}
