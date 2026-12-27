package com.xenithon.xbt.parsers;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class ArchiveHandler {
    private ArchiveHandler() {
    }

    public static Map<String, byte[]> readEntries(Path archive) throws IOException {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(archive))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = safeName(entry.getName());
                if (!entry.isDirectory()) {
                    entries.put(name, readAll(zip));
                }
                zip.closeEntry();
            }
        }
        return entries;
    }

    public static void extract(Path archive, Path destination) throws IOException {
        Files.createDirectories(destination);
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(archive))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                Path target = destination.resolve(safeName(entry.getName())).normalize();
                if (!target.startsWith(destination.normalize())) {
                    throw new SecurityException("Zip-Slip path traversal");
                }
                if (entry.isDirectory()) {
                    Files.createDirectories(target);
                } else {
                    Files.createDirectories(target.getParent());
                    Files.write(target, readAll(zip));
                }
                zip.closeEntry();
            }
        }
    }

    private static String safeName(String name) {
        String normalized = name.replace('\\', '/');
        Path path = Path.of(normalized);
        if (path.isAbsolute() || normalized.startsWith("../")
            || normalized.contains("/../")) {
            throw new SecurityException("Unsafe archive path " + name);
        }
        return normalized;
    }

    private static byte[] readAll(ZipInputStream zip) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = zip.read(buffer)) >= 0) {
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }
}
