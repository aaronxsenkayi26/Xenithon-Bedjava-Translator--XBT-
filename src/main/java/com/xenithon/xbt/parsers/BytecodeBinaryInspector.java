package com.xenithon.xbt.parsers;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class BytecodeBinaryInspector {
    public List<String> inspect(Path path) throws IOException {
        byte[] data = Files.readAllBytes(path);
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".class")) {
            return inspectClass(data);
        }
        if (name.endsWith(".dll")) {
            return inspectDll(data);
        }
        throw new IllegalArgumentException("Unsupported binary " + path);
    }

    public List<String> inspectClass(byte[] data) throws IOException {
        List<String> strings = new ArrayList<>();
        try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(data))) {
            if (input.readInt() != 0xcafebabe) {
                throw new IllegalArgumentException("Invalid class file");
            }
            input.readUnsignedShort();
            int major = input.readUnsignedShort();
            if (major < 45 || major > 68) {
                throw new IllegalArgumentException("Unsupported class version " + major);
            }
            int count = input.readUnsignedShort();
            for (int i = 1; i < count; i++) {
                int tag = input.readUnsignedByte();
                switch (tag) {
                    case 1 -> strings.add(input.readUTF());
                    case 3, 4 -> input.readInt();
                    case 5, 6 -> {
                        input.readLong();
                        i++;
                    }
                    case 7, 8, 16, 19, 20 -> input.readUnsignedShort();
                    case 9, 10, 11, 12, 17, 18 -> {
                        input.readUnsignedShort();
                        input.readUnsignedShort();
                    }
                    case 15 -> {
                        input.readUnsignedByte();
                        input.readUnsignedShort();
                    }
                    default -> throw new IllegalArgumentException("Unknown constant tag " + tag);
                }
            }
        }
        return strings.stream().filter(value -> value.contains(":")
            || value.contains("neoforged") || value.contains("forge")).toList();
    }

    public List<String> inspectDll(byte[] data) {
        List<String> strings = new ArrayList<>();
        String text = new String(data, StandardCharsets.ISO_8859_1);
        for (String token : text.split("[^A-Za-z0-9_.:/-]+")) {
            if (token.length() >= 4 && (token.contains(":")
                || token.contains("neoforged") || token.contains("forge"))) {
                strings.add(token);
            }
        }
        return strings;
    }
}
