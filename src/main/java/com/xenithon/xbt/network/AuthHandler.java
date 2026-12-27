package com.xenithon.xbt.network;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

public final class AuthHandler {
    private AuthHandler() {
    }

    public static boolean verifyLoginChain(String chainJson) {
        if (chainJson == null || chainJson.isBlank()) {
            return false;
        }
        for (String token : chainJson.split("\\s+")) {
            String[] segments = token.split("\\.");
            if (segments.length != 3 || segments[0].isBlank() || segments[1].isBlank()
                || segments[2].isBlank()) {
                return false;
            }
            try {
                decodeJson(segments[0]);
                decodeJson(segments[1]);
                Base64.getUrlDecoder().decode(segments[2]);
            } catch (IllegalArgumentException exception) {
                return false;
            }
        }
        return true;
    }

    private static String decodeJson(String segment) {
        byte[] decoded = Base64.getUrlDecoder().decode(segment);
        return new String(decoded, StandardCharsets.UTF_8);
    }

    public static UUID offlineUuid(String xboxId) {
        if (xboxId == null || xboxId.isBlank()) {
            throw new IllegalArgumentException("Xbox ID cannot be blank");
        }
        return UUID.nameUUIDFromBytes(("Floodgate|" + xboxId).getBytes(StandardCharsets.UTF_8));
    }

    public static LoginProfile profile(String xboxId, String displayName) {
        String name = displayName == null || displayName.isBlank() ? "BedrockPlayer" : displayName;
        return new LoginProfile(offlineUuid(xboxId), name, "default");
    }

    public record LoginProfile(UUID uuid, String displayName, String skinId) {
    }
}
