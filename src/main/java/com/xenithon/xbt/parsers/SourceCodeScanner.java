package com.xenithon.xbt.parsers;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SourceCodeScanner {
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private final long maxFileBytes;

    public SourceCodeScanner(long maxFileBytes) {
        if (maxFileBytes <= 0) {
            throw new IllegalArgumentException("maxFileBytes must be positive");
        }
        this.maxFileBytes = maxFileBytes;
    }

    public List<SourceSymbol> scan(Path root) throws IOException {
        List<SourceSymbol> symbols = new ArrayList<>();
        if (!Files.exists(root)) {
            return symbols;
        }
        try (var paths = Files.walk(root)) {
            for (Path path : paths.filter(Files::isRegularFile).toList()) {
                if (isSource(path) && Files.size(path) <= maxFileBytes) {
                    scanFile(path, symbols);
                }
            }
        }
        return symbols;
    }

    private void scanFile(Path path, List<SourceSymbol> symbols) throws IOException {
        String text = Files.readString(path, StandardCharsets.UTF_8);
        Matcher matcher = IDENTIFIER.matcher(text);
        while (matcher.find()) {
            symbols.add(new SourceSymbol(path, matcher.start(), matcher.group()));
        }
    }

    private boolean isSource(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".java") || name.endsWith(".kt") || name.endsWith(".scala")
            || name.endsWith(".groovy") || name.endsWith(".clj") || name.endsWith(".c")
            || name.endsWith(".cpp") || name.endsWith(".h") || name.endsWith(".hpp")
            || name.endsWith(".rs") || name.endsWith(".asm") || name.endsWith(".s");
    }

    public record SourceSymbol(Path path, int offset, String identifier) {
    }
}
