package com.xenithon.xbt.network;

import org.cloudburstmc.protocol.bedrock.packet.LoginPacket;
import org.cloudburstmc.protocol.bedrock.util.ChainValidationResult;
import org.cloudburstmc.protocol.bedrock.util.EncryptionUtils;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

public final class AuthHandler {
    private AuthHandler() {
    }

    public static LoginProfile authenticate(LoginPacket packet) throws Exception {
        if (packet == null || packet.getAuthPayload() == null) {
            throw new IllegalArgumentException("Login packet has no authentication payload");
        }
        ChainValidationResult result = EncryptionUtils.validatePayload(packet.getAuthPayload());
        ChainValidationResult.IdentityData identity = result.identityClaims().extraData;
        if (identity == null || identity.displayName == null || identity.displayName.isBlank()) {
            throw new IllegalStateException("Authentication identity is missing a display name");
        }
        String xuid = identity.xuid == null || identity.xuid.isBlank()
            ? identity.displayName : identity.xuid;
        String skinId = identity.minecraftId == null ? "default" : identity.minecraftId;
        return new LoginProfile(offlineUuid(xuid), identity.displayName, skinId, xuid, result.signed());
    }

    public static UUID offlineUuid(String xboxId) {
        if (xboxId == null || xboxId.isBlank()) {
            throw new IllegalArgumentException("Xbox ID cannot be blank");
        }
        return UUID.nameUUIDFromBytes(("Floodgate|" + xboxId).getBytes(StandardCharsets.UTF_8));
    }

    public static LoginProfile profile(String xboxId, String displayName) {
        String name = displayName == null || displayName.isBlank() ? "BedrockPlayer" : displayName;
        return new LoginProfile(offlineUuid(xboxId), name, "default", xboxId, false);
    }

    public record LoginProfile(UUID uuid, String displayName, String skinId,
                               String xuid, boolean signed) {
    }
}
