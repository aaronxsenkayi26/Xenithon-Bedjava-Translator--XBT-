package com.xenithon.xbt.translator;

import org.cloudburstmc.math.vector.Vector2f;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtList;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.protocol.bedrock.data.ChatRestrictionLevel;
import org.cloudburstmc.protocol.bedrock.data.GamePublishSetting;
import org.cloudburstmc.protocol.bedrock.data.GameType;
import org.cloudburstmc.protocol.bedrock.data.NetworkPermissions;
import org.cloudburstmc.protocol.bedrock.data.PlayerPermission;
import org.cloudburstmc.protocol.bedrock.data.SpawnBiomeType;
import org.cloudburstmc.protocol.bedrock.data.editor.EditorLevelMigrationVersion;
import org.cloudburstmc.protocol.bedrock.data.editor.WorldType;
import org.cloudburstmc.protocol.bedrock.packet.ResourcePackStackPacket;
import org.cloudburstmc.protocol.bedrock.packet.ResourcePacksInfoPacket;
import org.cloudburstmc.protocol.bedrock.packet.StartGamePacket;
import org.cloudburstmc.protocol.common.util.OptionalBoolean;

import java.util.UUID;

public final class BedrockPacketFactory {
    private BedrockPacketFactory() {
    }

    public static ResourcePacksInfoPacket resourcePacksInfo() {
        ResourcePacksInfoPacket packet = new ResourcePacksInfoPacket();
        packet.setForcedToAccept(false);
        packet.setHasAddonPacks(false);
        packet.setScriptingEnabled(false);
        packet.setVibrantVisualsForceDisabled(false);
        return packet;
    }

    public static ResourcePackStackPacket resourcePackStack() {
        ResourcePackStackPacket packet = new ResourcePackStackPacket();
        packet.setForcedToAccept(false);
        packet.setGameVersion("1.21.1");
        packet.setExperimentsPreviouslyToggled(false);
        return packet;
    }

    public static StartGamePacket startGame(int playerId, int chunkRadius, long seed,
                                             boolean hardcore, boolean flat) {
        StartGamePacket packet = new StartGamePacket();
        packet.setUniqueEntityId(playerId);
        packet.setRuntimeEntityId(playerId);
        packet.setPlayerGameType(hardcore ? GameType.ADVENTURE : GameType.SURVIVAL);
        packet.setPlayerPosition(Vector3f.from(0f, 64f, 0f));
        packet.setRotation(Vector2f.from(0f, 0f));
        packet.setSeed(seed);
        packet.setSpawnBiomeType(SpawnBiomeType.DEFAULT);
        packet.setCustomBiomeName("plains");
        packet.setDimensionId(0);
        packet.setGeneratorId(1);
        packet.setLevelGameType(hardcore ? GameType.ADVENTURE : GameType.SURVIVAL);
        packet.setDifficulty(1);
        packet.setDefaultSpawn(Vector3i.from(0, 64, 0));
        packet.setAchievementsDisabled(false);
        packet.setDayCycleStopTime(-1);
        packet.setEduEditionOffers(0);
        packet.setEduFeaturesEnabled(false);
        packet.setEducationProductionId("");
        packet.setRainLevel(0f);
        packet.setLightningLevel(0f);
        packet.setPlatformLockedContentConfirmed(false);
        packet.setMultiplayerGame(true);
        packet.setBroadcastingToLan(true);
        packet.setXblBroadcastMode(GamePublishSetting.PUBLIC);
        packet.setPlatformBroadcastMode(GamePublishSetting.PUBLIC);
        packet.setCommandsEnabled(true);
        packet.setTexturePacksRequired(false);
        packet.setBonusChestEnabled(false);
        packet.setStartingWithMap(false);
        packet.setTrustingPlayers(true);
        packet.setDefaultPlayerPermission(PlayerPermission.MEMBER);
        packet.setServerChunkTickRange(Math.max(4, chunkRadius));
        packet.setBehaviorPackLocked(false);
        packet.setResourcePackLocked(false);
        packet.setFromLockedWorldTemplate(false);
        packet.setUsingMsaGamertagsOnly(false);
        packet.setFromWorldTemplate(false);
        packet.setWorldTemplateOptionLocked(false);
        packet.setOnlySpawningV1Villagers(false);
        packet.setVanillaVersion("1.21.1");
        packet.setLimitedWorldWidth(0);
        packet.setLimitedWorldHeight(0);
        packet.setNetherType(false);
        packet.setForceExperimentalGameplay(OptionalBoolean.of(false));
        packet.setChatRestrictionLevel(ChatRestrictionLevel.NONE);
        packet.setDisablingPlayerInteractions(false);
        packet.setDisablingPersonas(false);
        packet.setDisablingCustomSkins(false);
        packet.setLevelId("xbt");
        packet.setLevelName("XBT");
        packet.setPremiumWorldTemplateId("");
        packet.setTrial(false);
        packet.setRewindHistorySize(40);
        packet.setServerAuthoritativeBlockBreaking(true);
        packet.setCurrentTick(0L);
        packet.setEnchantmentSeed(0);
        packet.setBlockPalette(blockPalette());
        packet.setMultiplayerCorrelationId("");
        packet.setInventoriesServerAuthoritative(true);
        packet.setServerEngine("XBT");
        packet.setPlayerPropertyData(NbtMap.EMPTY);
        packet.setBlockRegistryChecksum(0L);
        packet.setWorldTemplateId(UUID.randomUUID());
        packet.setEditorWorldType(WorldType.NON_EDITOR);
        packet.setClientSideGenerationEnabled(false);
        packet.setEmoteChatMuted(false);
        packet.setBlockNetworkIdsHashed(false);
        packet.setCreatedInEditor(false);
        packet.setExportedFromEditor(false);
        packet.setNetworkPermissions(NetworkPermissions.DEFAULT);
        packet.setHardcore(hardcore);
        packet.setServerId("xbt");
        packet.setWorldId("xbt");
        packet.setScenarioId("xbt");
        packet.setOwnerId("");
        packet.setTickDeathSystemsEnabled(true);
        packet.setLoggingChat(false);
        packet.setEditorLevelMigrationVersion(EditorLevelMigrationVersion.LEGACY);
        return packet;
    }

    private static NbtList<NbtMap> blockPalette() {
        NbtMap air = NbtMap.builder()
            .putString("name", "minecraft:air")
            .putCompound("states", NbtMap.EMPTY)
            .putInt("version", 17959425)
            .build();
        NbtMap stone = NbtMap.builder()
            .putString("name", "minecraft:stone")
            .putCompound("states", NbtMap.EMPTY)
            .putInt("version", 17959425)
            .build();
        return new NbtList<>(NbtType.COMPOUND, air, stone);
    }
}
