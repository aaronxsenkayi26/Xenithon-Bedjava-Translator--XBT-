package com.xenithon.xbt.translator;

import com.xenithon.xbt.registry.BlockMapper;
import com.xenithon.xbt.registry.EntityMapper;
import com.xenithon.xbt.registry.ItemMapper;
import com.xenithon.xbt.session.PlayerSession;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ClientboundDisconnectPacket;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerChatPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetChunkCacheCenterPacket;
import net.minecraft.network.protocol.game.ClientboundSetChunkCacheRadiusPacket;
import net.minecraft.network.protocol.game.ClientboundSetDefaultSpawnPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityLinkPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerAbilitiesPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.DisconnectFailReason;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityLinkData;
import org.cloudburstmc.protocol.bedrock.data.inventory.ItemData;
import org.cloudburstmc.protocol.bedrock.data.definitions.SimpleItemDefinition;
import org.cloudburstmc.protocol.bedrock.packet.AddEntityPacket;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.ChunkRadiusUpdatedPacket;
import org.cloudburstmc.protocol.bedrock.packet.DisconnectPacket;
import org.cloudburstmc.protocol.bedrock.packet.InventoryContentPacket;
import org.cloudburstmc.protocol.bedrock.packet.InventorySlotPacket;
import org.cloudburstmc.protocol.bedrock.packet.MoveEntityDeltaPacket;
import org.cloudburstmc.protocol.bedrock.packet.MovePlayerPacket;
import org.cloudburstmc.protocol.bedrock.packet.NetworkChunkPublisherUpdatePacket;
import org.cloudburstmc.protocol.bedrock.packet.NetworkStackLatencyPacket;
import org.cloudburstmc.protocol.bedrock.packet.PlayerListPacket;
import org.cloudburstmc.protocol.bedrock.packet.RemoveEntityPacket;
import org.cloudburstmc.protocol.bedrock.packet.ScriptMessagePacket;
import org.cloudburstmc.protocol.bedrock.packet.SetEntityDataPacket;
import org.cloudburstmc.protocol.bedrock.packet.SetEntityLinkPacket;
import org.cloudburstmc.protocol.bedrock.packet.SetEntityMotionPacket;
import org.cloudburstmc.protocol.bedrock.packet.SetHealthPacket;
import org.cloudburstmc.protocol.bedrock.packet.SetSpawnPositionPacket;
import org.cloudburstmc.protocol.bedrock.packet.SetTimePacket;
import org.cloudburstmc.protocol.bedrock.packet.TextPacket;
import org.cloudburstmc.protocol.bedrock.packet.UpdateAbilitiesPacket;
import org.cloudburstmc.protocol.bedrock.packet.UpdateAttributesPacket;

import java.util.ArrayList;
import java.util.List;

public final class JavaPacketBridge {
    private final PlayerSession session;
    private final MinecraftServer server;
    private final BlockMapper blockMapper;
    private final EntityMapper entityMapper;
    private final ItemMapper itemMapper;

    public JavaPacketBridge(PlayerSession session, MinecraftServer server,
                            BlockMapper blockMapper, EntityMapper entityMapper,
                            ItemMapper itemMapper) {
        this.session = session;
        this.server = server;
        this.blockMapper = blockMapper;
        this.entityMapper = entityMapper;
        this.itemMapper = itemMapper;
    }

    public void handlePacket(Packet<?> packet) {
        if (packet instanceof ClientboundLevelChunkWithLightPacket chunk) {
            send(JavaChunkTranslator.translate(chunk, blockMapper));
        } else if (packet instanceof ClientboundAddEntityPacket add) {
            handleAddEntity(add);
        } else if (packet instanceof ClientboundRemoveEntitiesPacket remove) {
            handleRemoveEntities(remove);
        } else if (packet instanceof ClientboundSetEntityMotionPacket motion) {
            handleMotion(motion);
        } else if (packet instanceof ClientboundTeleportEntityPacket teleport) {
            handleTeleport(teleport);
        } else if (packet instanceof ClientboundMoveEntityPacket move) {
            handleMoveEntity(move);
        } else if (packet instanceof ClientboundSetEntityDataPacket data) {
            handleEntityData(data);
        } else if (packet instanceof ClientboundSetEntityLinkPacket link) {
            handleEntityLink(link);
        } else if (packet instanceof ClientboundContainerSetContentPacket content) {
            handleContainerContent(content);
        } else if (packet instanceof ClientboundContainerSetSlotPacket slot) {
            handleContainerSlot(slot);
        } else if (packet instanceof ClientboundSetCarriedItemPacket carried) {
            handleCarriedItem(carried);
        } else if (packet instanceof ClientboundSystemChatPacket chat) {
            sendText(chat.content().getString(), TextPacket.Type.SYSTEM);
        } else if (packet instanceof ClientboundPlayerChatPacket chat) {
            sendText(chat.unsignedContent().getString(), TextPacket.Type.CHAT);
        } else if (packet instanceof ClientboundCustomPayloadPacket custom) {
            ScriptMessagePacket event = new ScriptMessagePacket();
            event.setChannel(custom.payload().type().id().toString());
            event.setMessage(custom.payload().toString());
            send(event);
        } else if (packet instanceof ClientboundKeepAlivePacket keepAlive) {
            NetworkStackLatencyPacket latency = new NetworkStackLatencyPacket();
            latency.setTimestamp(keepAlive.getId());
            latency.setFromServer(true);
            send(latency);
        } else if (packet instanceof ClientboundDisconnectPacket disconnect) {
            DisconnectPacket bedrock = new DisconnectPacket();
            bedrock.setReason(DisconnectFailReason.UNKNOWN);
            bedrock.setKickMessage(disconnect.reason().getString());
            bedrock.setMessageSkipped(false);
            send(bedrock);
        } else if (packet instanceof ClientboundSetHealthPacket health) {
            SetHealthPacket bedrock = new SetHealthPacket();
            bedrock.setHealth(Math.round(health.getHealth()));
            send(bedrock);
        } else if (packet instanceof ClientboundUpdateAttributesPacket attributes) {
            UpdateAttributesPacket bedrock = new UpdateAttributesPacket();
            bedrock.setRuntimeEntityId(attributes.getEntityId());
            send(bedrock);
        } else if (packet instanceof ClientboundSetTimePacket time) {
            SetTimePacket bedrock = new SetTimePacket();
            bedrock.setTime((int) (time.getDayTime() & Integer.MAX_VALUE));
            send(bedrock);
        } else if (packet instanceof ClientboundSetDefaultSpawnPositionPacket spawn) {
            SetSpawnPositionPacket bedrock = new SetSpawnPositionPacket();
            bedrock.setSpawnType(SetSpawnPositionPacket.Type.WORLD_SPAWN);
            bedrock.setBlockPosition(Vector3i.from(spawn.getPos().getX(),
                spawn.getPos().getY(), spawn.getPos().getZ()));
            bedrock.setDimensionId(0);
            send(bedrock);
        } else if (packet instanceof ClientboundSetChunkCacheRadiusPacket radius) {
            ChunkRadiusUpdatedPacket bedrock = new ChunkRadiusUpdatedPacket();
            bedrock.setRadius(radius.getRadius());
            send(bedrock);
        } else if (packet instanceof ClientboundSetChunkCacheCenterPacket center) {
            NetworkChunkPublisherUpdatePacket bedrock = new NetworkChunkPublisherUpdatePacket();
            bedrock.setPosition(Vector3i.from(center.getX() << 4, 64, center.getZ() << 4));
            bedrock.setRadius(16);
            send(bedrock);
        } else if (packet instanceof ClientboundPlayerAbilitiesPacket) {
            UpdateAbilitiesPacket bedrock = new UpdateAbilitiesPacket();
            bedrock.setUniqueEntityId(1);
            send(bedrock);
        } else if (packet instanceof ClientboundPlayerPositionPacket position) {
            MovePlayerPacket bedrock = new MovePlayerPacket();
            bedrock.setRuntimeEntityId(1);
            bedrock.setPosition(Vector3f.from(position.getX(), position.getY(), position.getZ()));
            bedrock.setRotation(Vector3f.from(position.getXRot(), position.getYRot(), position.getYRot()));
            bedrock.setMode(MovePlayerPacket.Mode.NORMAL);
            bedrock.setOnGround(true);
            send(bedrock);
        } else if (packet instanceof ClientboundLoginPacket login) {
            send(BedrockPacketFactory.startGame(
                login.playerId(),
                login.chunkRadius(),
                login.commonPlayerSpawnInfo().seed(),
                login.hardcore(),
                login.commonPlayerSpawnInfo().isFlat()
            ));
        } else if (packet instanceof ClientboundPlayerInfoUpdatePacket playerInfo) {
            handlePlayerInfo(playerInfo);
        } else if (packet instanceof ClientboundPlayerInfoRemovePacket playerRemove) {
            handlePlayerRemove(playerRemove);
        }
    }

    private void handleAddEntity(ClientboundAddEntityPacket packet) {
        AddEntityPacket bedrock = new AddEntityPacket();
        bedrock.setUniqueEntityId(packet.getId());
        bedrock.setRuntimeEntityId(packet.getId());
        String javaId = BuiltInRegistries.ENTITY_TYPE.getKey(packet.getType()).toString();
        bedrock.setIdentifier(entityMapper.resolve(javaId));
        bedrock.setEntityType(0);
        bedrock.setPosition(Vector3f.from(packet.getX(), packet.getY(), packet.getZ()));
        bedrock.setMotion(Vector3f.from(packet.getXa(), packet.getYa(), packet.getZa()));
        bedrock.setRotation(org.cloudburstmc.math.vector.Vector2f.from(
            packet.getYRot(), packet.getXRot()));
        bedrock.setHeadRotation(packet.getYHeadRot());
        bedrock.setBodyRotation(packet.getYRot());
        send(bedrock);
    }

    private void handleRemoveEntities(ClientboundRemoveEntitiesPacket packet) {
        for (int id : packet.getEntityIds()) {
            RemoveEntityPacket bedrock = new RemoveEntityPacket();
            bedrock.setUniqueEntityId(id);
            send(bedrock);
        }
    }

    private void handleMotion(ClientboundSetEntityMotionPacket packet) {
        SetEntityMotionPacket bedrock = new SetEntityMotionPacket();
        bedrock.setRuntimeEntityId(packet.getId());
        bedrock.setMotion(Vector3f.from(packet.getXa(), packet.getYa(), packet.getZa()));
        send(bedrock);
    }

    private void handleTeleport(ClientboundTeleportEntityPacket packet) {
        MoveEntityDeltaPacket bedrock = new MoveEntityDeltaPacket();
        bedrock.setRuntimeEntityId(packet.getId());
        bedrock.setX((float) packet.getX());
        bedrock.setY((float) packet.getY());
        bedrock.setZ((float) packet.getZ());
        bedrock.setPitch(packet.getxRot() * 360f / 256f);
        bedrock.setYaw(packet.getyRot() * 360f / 256f);
        bedrock.setOnGround(packet.isOnGround());
        bedrock.getFlags().add(MoveEntityDeltaPacket.Flag.HAS_X);
        bedrock.getFlags().add(MoveEntityDeltaPacket.Flag.HAS_Y);
        bedrock.getFlags().add(MoveEntityDeltaPacket.Flag.HAS_Z);
        bedrock.getFlags().add(MoveEntityDeltaPacket.Flag.HAS_PITCH);
        bedrock.getFlags().add(MoveEntityDeltaPacket.Flag.HAS_YAW);
        bedrock.getFlags().add(MoveEntityDeltaPacket.Flag.TELEPORTING);
        send(bedrock);
    }

    private void handleMoveEntity(ClientboundMoveEntityPacket packet) {
        MoveEntityDeltaPacket bedrock = new MoveEntityDeltaPacket();
        bedrock.setRuntimeEntityId(entityId(packet));
        bedrock.setPitch(packet.getxRot() * 360f / 256f);
        bedrock.setYaw(packet.getyRot() * 360f / 256f);
        bedrock.setOnGround(packet.isOnGround());
        if (packet.hasPosition()) {
            bedrock.getFlags().add(MoveEntityDeltaPacket.Flag.HAS_X);
            bedrock.getFlags().add(MoveEntityDeltaPacket.Flag.HAS_Y);
            bedrock.getFlags().add(MoveEntityDeltaPacket.Flag.HAS_Z);
        }
        if (packet.hasRotation()) {
            bedrock.getFlags().add(MoveEntityDeltaPacket.Flag.HAS_PITCH);
            bedrock.getFlags().add(MoveEntityDeltaPacket.Flag.HAS_YAW);
        }
        send(bedrock);
    }

    private int entityId(ClientboundMoveEntityPacket packet) {
        if (server != null) {
            return packet.getEntity(server.overworld()).getId();
        }
        try {
            var field = ClientboundMoveEntityPacket.class.getDeclaredField("entityId");
            field.setAccessible(true);
            return field.getInt(packet);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Unable to read Java entity ID", exception);
        }
    }

    private void handleEntityData(ClientboundSetEntityDataPacket packet) {
        SetEntityDataPacket bedrock = new SetEntityDataPacket();
        bedrock.setRuntimeEntityId(packet.id());
        bedrock.setTick(0);
        send(bedrock);
    }

    private void handleEntityLink(ClientboundSetEntityLinkPacket packet) {
        SetEntityLinkPacket bedrock = new SetEntityLinkPacket();
        EntityLinkData link = new EntityLinkData(
            packet.getSourceId(),
            packet.getDestId(),
            packet.getDestId() == 0 ? EntityLinkData.Type.REMOVE : EntityLinkData.Type.RIDER,
            false,
            false,
            0f
        );
        bedrock.setEntityLink(link);
        send(bedrock);
    }

    private void handleContainerContent(ClientboundContainerSetContentPacket packet) {
        InventoryContentPacket bedrock = new InventoryContentPacket();
        bedrock.setContainerId(packet.getContainerId());
        List<ItemData> items = new ArrayList<>(packet.getItems().size());
        for (ItemStack item : packet.getItems()) {
            items.add(itemData(item));
        }
        bedrock.setContents(items);
        bedrock.setStorageItem(ItemData.AIR);
        send(bedrock);
    }

    private void handleContainerSlot(ClientboundContainerSetSlotPacket packet) {
        InventorySlotPacket bedrock = new InventorySlotPacket();
        bedrock.setContainerId(packet.getContainerId());
        bedrock.setSlot(packet.getSlot());
        bedrock.setItem(itemData(packet.getItem()));
        send(bedrock);
    }

    private void handleCarriedItem(ClientboundSetCarriedItemPacket packet) {
        InventorySlotPacket bedrock = new InventorySlotPacket();
        bedrock.setContainerId(0);
        bedrock.setSlot(packet.getSlot());
        bedrock.setItem(ItemData.AIR);
        send(bedrock);
    }

    private ItemData itemData(ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemData.AIR;
        }
        String javaId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        String bedrockId = itemMapper.resolve(javaId);
        int runtimeId = Math.abs(bedrockId.hashCode());
        return ItemData.builder()
            .definition(new SimpleItemDefinition(bedrockId, runtimeId, false))
            .damage(stack.getDamageValue())
            .count(stack.getCount())
            .build();
    }

    private void handlePlayerInfo(ClientboundPlayerInfoUpdatePacket packet) {
        PlayerListPacket bedrock = new PlayerListPacket();
        for (ClientboundPlayerInfoUpdatePacket.Entry entry : packet.entries()) {
            PlayerListPacket.Entry player = new PlayerListPacket.Entry(entry.profileId());
            player.setAction(PlayerListPacket.Action.ADD);
            player.setEntityId(0);
            player.setName(entry.profile().getName());
            player.setXuid(entry.profileId().toString());
            player.setPlatformChatId("");
            player.setSkin(null);
            bedrock.getEntries().add(player);
        }
        send(bedrock);
    }

    private void handlePlayerRemove(ClientboundPlayerInfoRemovePacket packet) {
        PlayerListPacket bedrock = new PlayerListPacket();
        for (java.util.UUID uuid : packet.profileIds()) {
            PlayerListPacket.Entry player = new PlayerListPacket.Entry(uuid);
            player.setAction(PlayerListPacket.Action.REMOVE);
            bedrock.getEntries().add(player);
        }
        send(bedrock);
    }

    private void sendText(String message, TextPacket.Type type) {
        TextPacket bedrock = new TextPacket();
        bedrock.setType(type);
        bedrock.setMessage(message);
        bedrock.setFilteredMessage(message);
        bedrock.setNeedsTranslation(false);
        bedrock.setXuid("");
        bedrock.setPlatformChatId("");
        send(bedrock);
    }

    private void send(BedrockPacket packet) {
        if (session.bedrockSession() != null && session.bedrockSession().isConnected()) {
            session.bedrockSession().sendPacket(packet);
        }
    }
}
