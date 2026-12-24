package com.xenithon.xbt.parsers;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public final class AssetShaderConverter {
    public void validatePng(Path path) throws IOException {
        BufferedImage image = ImageIO.read(path.toFile());
        if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0) {
            throw new IOException("Invalid PNG " + path);
        }
    }

    public String convertShader(String shader) {
        return shader.replace("gl_FragColor", "outFragColor")
            .replace("texture2D(", "texture(")
            .replace("gl_FragCoord", "fragCoord");
    }

    public Path convert(Path source, Path destination) throws IOException {
        String name = source.getFileName().toString().toLowerCase(Locale.ROOT);
        Files.createDirectories(destination.getParent());
        if (name.endsWith(".png")) {
            validatePng(source);
            Files.copy(source, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } else if (name.endsWith(".glsl") || name.endsWith(".fsh")
            || name.endsWith(".vsh")) {
            String converted = convertShader(Files.readString(source, StandardCharsets.UTF_8));
            Files.writeString(destination, converted, StandardCharsets.UTF_8);
        } else {
            Files.copy(source, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
        return destination;
    }
}
