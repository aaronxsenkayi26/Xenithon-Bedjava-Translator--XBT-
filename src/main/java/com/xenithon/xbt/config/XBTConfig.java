package com.xenithon.xbt.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class XBTConfig {
    private final int bedrockPort;
    private final String javaHost;
    private final int javaPort;
    private final String motd;
    private final int maxPlayers;
    private final long maxPackSizeBytes;
    private final boolean xboxLive;
    private final boolean floodgateStyleUuid;
    private final Map<String, Boolean> modToggles;

    private XBTConfig(int bedrockPort, String javaHost, int javaPort, String motd,
                      int maxPlayers, long maxPackSizeBytes, boolean xboxLive,
                      boolean floodgateStyleUuid, Map<String, Boolean> modToggles) {
        this.bedrockPort = bedrockPort;
        this.javaHost = javaHost;
        this.javaPort = javaPort;
        this.motd = motd;
        this.maxPlayers = maxPlayers;
        this.maxPackSizeBytes = maxPackSizeBytes;
        this.xboxLive = xboxLive;
        this.floodgateStyleUuid = floodgateStyleUuid;
        this.modToggles = Map.copyOf(modToggles);
    }

    public static XBTConfig load(Path path) throws IOException {
        if (!Files.exists(path)) {
            Files.createDirectories(path.getParent());
            Files.writeString(path, defaultConfig(), StandardCharsets.UTF_8);
        }
        Map<String, String> values = parse(Files.readString(path, StandardCharsets.UTF_8));
        int bedrockPort = port(values.getOrDefault("bedrock.udpPort", "19132"), "bedrock UDP");
        int javaPort = port(values.getOrDefault("java.port", "25565"), "Java");
        String host = values.getOrDefault("java.host", "127.0.0.1");
        if (host.isBlank()) {
            throw new IllegalArgumentException("java.host cannot be blank");
        }
        Map<String, Boolean> toggles = new LinkedHashMap<>();
        for (String key : values.keySet()) {
            if (key.startsWith("mods.")) {
                toggles.put(key.substring(5), booleanValue(values.get(key)));
            }
        }
        return new XBTConfig(
            bedrockPort,
            host,
            javaPort,
            values.getOrDefault("bedrock.motd", "Xenithon Bedjava Translator"),
            positive(values.getOrDefault("bedrock.maxPlayers", "100"), "max players"),
            positive(values.getOrDefault("bedrock.maxPackSizeBytes", "67108864"), "pack size"),
            booleanValue(values.getOrDefault("auth.xboxLive", "true")),
            booleanValue(values.getOrDefault("auth.floodgateStyleUuid", "true")),
            toggles
        );
    }

    private static Map<String, String> parse(String text) {
        Map<String, String> values = new LinkedHashMap<>();
        String section = "";
        for (String raw : text.split("\\R")) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (line.endsWith(":") && !line.contains(" ")) {
                section = line.substring(0, line.length() - 1);
                continue;
            }
            int colon = line.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            String key = line.substring(0, colon).trim();
            String value = line.substring(colon + 1).trim();
            if (value.startsWith("\"") && value.endsWith("\"")) {
                value = value.substring(1, value.length() - 1);
            }
            values.put(section.isEmpty() ? key : section + "." + key, value);
        }
        return values;
    }

    private static int port(String value, String name) {
        int result = Integer.parseInt(value);
        if (result < 1 || result > 65535) {
            throw new IllegalArgumentException(name + " port is outside 1-65535");
        }
        return result;
    }

    private static int positive(String value, String name) {
        int result = Integer.parseInt(value);
        if (result <= 0) {
            throw new IllegalArgumentException(name + " must be positive");
        }
        return result;
    }

    private static boolean booleanValue(String value) {
        return Boolean.parseBoolean(value);
    }

    private static String defaultConfig() {
        return """
            bedrock:
              udpPort: 19132
              motd: "Xenithon Bedjava Translator"
              maxPlayers: 100
              maxPackSizeBytes: 67108864
            java:
              host: "127.0.0.1"
              port: 25565
            auth:
              xboxLive: true
              floodgateStyleUuid: true
            mods:
              create: true
              tacZ: true
              farmersDelight: true
              ae2: true
              xaeros: true
              securityCraft: true
              jei: true
              essential: true
            """;
    }

    public int bedrockPort() { return bedrockPort; }
    public String javaHost() { return javaHost; }
    public int javaPort() { return javaPort; }
    public String motd() { return motd; }
    public int maxPlayers() { return maxPlayers; }
    public long maxPackSizeBytes() { return maxPackSizeBytes; }
    public boolean xboxLive() { return xboxLive; }
    public boolean floodgateStyleUuid() { return floodgateStyleUuid; }
    public boolean isModEnabled(String mod) {
        return modToggles.getOrDefault(mod, true);
    }
}
