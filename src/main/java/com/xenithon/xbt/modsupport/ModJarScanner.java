package com.xenithon.xbt.modsupport;

import com.xenithon.xbt.parsers.ArchiveHandler;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ModJarScanner {
    private final Path modsDirectory;
    private final Path resourcepacksDirectory;

    public ModJarScanner(Path modsDirectory, Path resourcepacksDirectory) {
        this.modsDirectory = modsDirectory;
        this.resourcepacksDirectory = resourcepacksDirectory;
    }

    public List<Path> scan() throws IOException {
        List<Path> assets = new ArrayList<>();
        scanDirectory(modsDirectory, assets);
        scanDirectory(resourcepacksDirectory, assets);
        return assets;
    }

    private void scanDirectory(Path directory, List<Path> assets) throws IOException {
        if (!Files.exists(directory)) {
            return;
        }
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.filter(Files::isRegularFile).toList()) {
                String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
                if (name.endsWith(".disabled") || name.endsWith(".lock") || name.endsWith(".bak")) {
                    continue;
                }
                if (name.endsWith(".jar") || name.endsWith(".zip") || name.endsWith(".mrpack")) {
                    extractAssets(path, assets);
                } else if (isAsset(name)) {
                    assets.add(path);
                }
            }
        }
    }

    private void extractAssets(Path archive, List<Path> assets) throws IOException {
        Map<String, byte[]> entries = ArchiveHandler.readEntries(archive);
        Path temp = Files.createTempDirectory("xbt-assets-");
        for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
            if (!isAsset(entry.getKey().toLowerCase(Locale.ROOT))) {
                continue;
            }
            Path target = temp.resolve(entry.getKey()).normalize();
            Files.createDirectories(target.getParent());
            Files.write(target, entry.getValue());
            assets.add(target);
        }
    }

    private boolean isAsset(String name) {
        return name.endsWith(".png") || name.endsWith(".json") || name.endsWith(".json5")
            || name.endsWith(".glsl") || name.endsWith(".fsh") || name.endsWith(".vsh")
            || name.endsWith(".material") || name.endsWith(".molang")
            || name.endsWith(".mcfunction") || name.endsWith(".ts");
    }
}
