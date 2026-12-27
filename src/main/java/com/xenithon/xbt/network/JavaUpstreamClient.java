package com.xenithon.xbt.network;

import com.xenithon.xbt.registry.BlockMapper;
import com.xenithon.xbt.registry.EntityMapper;
import com.xenithon.xbt.registry.ItemMapper;
import com.xenithon.xbt.session.PlayerSession;
import com.xenithon.xbt.translator.JavaPacketBridge;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.PacketListener;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import net.minecraft.network.protocol.common.ServerboundClientInformationPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundPongPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.configuration.ClientConfigurationPacketListener;
import net.minecraft.network.protocol.configuration.ConfigurationProtocols;
import net.minecraft.network.protocol.configuration.ServerboundFinishConfigurationPacket;
import net.minecraft.network.protocol.configuration.ServerboundSelectKnownPacks;
import net.minecraft.network.protocol.cookie.ClientboundCookieRequestPacket;
import net.minecraft.network.protocol.cookie.ServerboundCookieResponsePacket;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.network.protocol.game.ServerboundConfigurationAcknowledgedPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundChatPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerAbilitiesPacket;
import net.minecraft.network.protocol.login.ClientLoginPacketListener;
import net.minecraft.network.protocol.login.ClientboundGameProfilePacket;
import net.minecraft.network.protocol.login.ClientboundHelloPacket;
import net.minecraft.network.protocol.login.ClientboundLoginCompressionPacket;
import net.minecraft.network.protocol.login.ClientboundCustomQueryPacket;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import net.minecraft.network.protocol.login.ServerboundKeyPacket;
import net.minecraft.network.protocol.login.ServerboundLoginAcknowledgedPacket;
import net.minecraft.network.protocol.login.ServerboundCustomQueryAnswerPacket;
import net.minecraft.network.protocol.login.custom.CustomQueryAnswerPayload;
import net.minecraft.network.protocol.game.ServerGamePacketListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.util.Crypt;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.network.chat.LastSeenMessages;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import java.io.IOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.BitSet;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public final class JavaUpstreamClient implements AutoCloseable {
    private final PlayerSession session;
    private final AtomicBoolean connected = new AtomicBoolean();
    private volatile Connection connection;
    private volatile JavaPacketBridge bridge;
    private volatile AuthHandler.LoginProfile profile;
    private volatile MinecraftServer server;
    private volatile RegistryAccess registryAccess;
    private volatile ClientLoginPacketListener loginListener;
    private volatile ClientConfigurationPacketListener configurationListener;
    private volatile ClientGamePacketListener gameListener;

    public JavaUpstreamClient(PlayerSession session) {
        this.session = session;
    }

    public void connect(InetSocketAddress address, AuthHandler.LoginProfile profile,
                        MinecraftServer server, BlockMapper blockMapper,
                        EntityMapper entityMapper, ItemMapper itemMapper) throws IOException {
        connect(Connection.connectToServer(address, false, null),
            profile, server, blockMapper, entityMapper, itemMapper);
    }

    public void connect(SocketAddress localAddress, AuthHandler.LoginProfile profile,
                        MinecraftServer server, BlockMapper blockMapper,
                        EntityMapper entityMapper, ItemMapper itemMapper) throws IOException {
        connect(Connection.connectToLocalServer(localAddress),
            profile, server, blockMapper, entityMapper, itemMapper);
    }

    private void connect(Connection newConnection, AuthHandler.LoginProfile profile,
                         MinecraftServer server, BlockMapper blockMapper,
                         EntityMapper entityMapper, ItemMapper itemMapper) {
        if (!connected.compareAndSet(false, true)) {
            return;
        }
        connection = newConnection;
        this.profile = profile;
        this.server = server;
        registryAccess = server == null ? RegistryAccess.EMPTY : server.registryAccess();
        bridge = new JavaPacketBridge(session, server, blockMapper, entityMapper, itemMapper);
        gameListener = createGameListener();
        configurationListener = createConfigurationListener();
        loginListener = createLoginListener();
        connection.initiateServerboundPlayConnection("localhost", 25565, loginListener);
    }

    private ClientLoginPacketListener createLoginListener() {
        return proxy(ClientLoginPacketListener.class, ConnectionProtocol.LOGIN,
            (proxy, method, args) -> {
                switch (method.getName()) {
                    case "handleHello" -> handleHello((ClientboundHelloPacket) args[0]);
                    case "handleGameProfile" -> handleGameProfile((ClientboundGameProfilePacket) args[0]);
                    case "handleCompression" ->
                        connection.setupCompression(((ClientboundLoginCompressionPacket) args[0]).getCompressionThreshold(), false);
                    case "handleCustomQuery" -> handleCustomQuery((ClientboundCustomQueryPacket) args[0]);
                    case "handleRequestCookie" -> handleCookieRequest((ClientboundCookieRequestPacket) args[0]);
                    case "handleDisconnect" -> session.close();
                    case "onDisconnect" -> session.close();
                    default -> {
                        if (method.getName().startsWith("handle") && args != null
                            && args.length > 0 && args[0] instanceof Packet<?> packet) {
                            bridge.handlePacket(packet);
                        }
                    }
                }
                return defaultValue(method.getReturnType());
            });
    }

    private ClientConfigurationPacketListener createConfigurationListener() {
        return proxy(ClientConfigurationPacketListener.class, ConnectionProtocol.CONFIGURATION,
            (proxy, method, args) -> {
                switch (method.getName()) {
                    case "handleConfigurationFinished" -> {
                        connection.send(ServerboundFinishConfigurationPacket.INSTANCE);
                        setupGameProtocol();
                    }
                    case "handleSelectKnownPacks" ->
                        connection.send(new ServerboundSelectKnownPacks(List.of()));
                    case "handleKeepAlive" ->
                        connection.send(new ServerboundKeepAlivePacket(
                            ((net.minecraft.network.protocol.common.ClientboundKeepAlivePacket) args[0]).getId()));
                    case "handlePing" ->
                        connection.send(new ServerboundPongPacket(
                            ((net.minecraft.network.protocol.common.ClientboundPingPacket) args[0]).getId()));
                    case "handleRequestCookie" -> handleCookieRequest((ClientboundCookieRequestPacket) args[0]);
                    case "handleDisconnect" -> session.close();
                    case "onDisconnect" -> session.close();
                    default -> {
                        if (method.getName().startsWith("handle") && args != null
                            && args.length > 0 && args[0] instanceof Packet<?> packet) {
                            bridge.handlePacket(packet);
                        }
                    }
                }
                return defaultValue(method.getReturnType());
            });
    }

    private ClientGamePacketListener createGameListener() {
        return proxy(ClientGamePacketListener.class, ConnectionProtocol.PLAY,
            (proxy, method, args) -> {
                switch (method.getName()) {
                    case "handleConfigurationStart" -> {
                        connection.send(ServerboundConfigurationAcknowledgedPacket.INSTANCE);
                        setupConfigurationProtocol();
                    }
                    case "handleKeepAlive" ->
                        connection.send(new ServerboundKeepAlivePacket(
                            ((ClientboundKeepAlivePacket) args[0]).getId()));
                    case "handlePing" ->
                        connection.send(new ServerboundPongPacket(
                            ((ClientboundPingPacket) args[0]).getId()));
                    case "handleRequestCookie" -> handleCookieRequest((ClientboundCookieRequestPacket) args[0]);
                    case "handleDisconnect" -> session.close();
                    case "onDisconnect" -> session.close();
                    default -> {
                        if (method.getName().startsWith("handle") && args != null
                            && args.length > 0 && args[0] instanceof Packet<?> packet) {
                            bridge.handlePacket(packet);
                        }
                    }
                }
                return defaultValue(method.getReturnType());
            });
    }

    private <T extends PacketListener> T proxy(Class<T> type, ConnectionProtocol protocol,
                                               InvocationHandler handler) {
        InvocationHandler wrapped = (proxy, method, args) -> {
            if ("protocol".equals(method.getName())) {
                return protocol;
            }
            if ("flow".equals(method.getName())) {
                return PacketFlow.CLIENTBOUND;
            }
            if ("isAcceptingMessages".equals(method.getName())) {
                return true;
            }
            if ("shouldHandleMessage".equals(method.getName())) {
                return true;
            }
            if ("toString".equals(method.getName())) {
                return type.getSimpleName() + "Proxy";
            }
            if ("hashCode".equals(method.getName())) {
                return System.identityHashCode(proxy);
            }
            if ("equals".equals(method.getName())) {
                return proxy == args[0];
            }
            return handler.invoke(proxy, method, args);
        };
        @SuppressWarnings("unchecked")
        T result = (T) Proxy.newProxyInstance(type.getClassLoader(), new Class[]{type}, wrapped);
        return result;
    }

    private void handleHello(ClientboundHelloPacket packet) {
        try {
            connection.send(new ServerboundHelloPacket(profile.displayName(), profile.uuid()));
            SecretKey secret = Crypt.generateSecretKey();
            connection.send(new ServerboundKeyPacket(secret, packet.getPublicKey(), packet.getChallenge()));
            connection.setEncryptionKey(
                Crypt.getCipher(Cipher.DECRYPT_MODE, secret),
                Crypt.getCipher(Cipher.ENCRYPT_MODE, secret)
            );
        } catch (Exception exception) {
            session.close();
            throw new IllegalStateException("Unable to complete Java login encryption", exception);
        }
    }

    private void handleGameProfile(ClientboundGameProfilePacket packet) {
        connection.send(ServerboundLoginAcknowledgedPacket.INSTANCE);
        setupConfigurationProtocol();
    }

    private void handleCustomQuery(ClientboundCustomQueryPacket packet) {
        connection.send(new ServerboundCustomQueryAnswerPacket(
            packet.transactionId(),
            new CustomQueryAnswerPayload() {
                @Override
                public void write(net.minecraft.network.FriendlyByteBuf buffer) {
                }
            }
        ));
    }

    private void handleCookieRequest(ClientboundCookieRequestPacket packet) {
        connection.send(new ServerboundCookieResponsePacket(packet.key(), new byte[0]));
    }

    private void setupConfigurationProtocol() {
        connection.setupInboundProtocol(ConfigurationProtocols.CLIENTBOUND, configurationListener);
        connection.setupOutboundProtocol(ConfigurationProtocols.SERVERBOUND);
    }

    private void setupGameProtocol() {
        ProtocolInfo<ClientGamePacketListener> clientbound =
            GameProtocols.CLIENTBOUND_TEMPLATE.bind(buffer ->
                new RegistryFriendlyByteBuf(buffer, registryAccess,
                    net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE));
        ProtocolInfo<ServerGamePacketListener> serverbound =
            GameProtocols.SERVERBOUND_TEMPLATE.bind(buffer ->
                new RegistryFriendlyByteBuf(buffer, registryAccess,
                    net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE));
        connection.setupInboundProtocol(clientbound, gameListener);
        connection.setupOutboundProtocol(serverbound);
    }

    public void sendPacket(Packet<?> packet) {
        Connection active = connection;
        if (active != null && active.isConnected()) {
            active.send(packet);
        }
    }

    public void sendMovement(double x, double y, double z, float yaw, float pitch,
                             boolean onGround) {
        sendPacket(new ServerboundMovePlayerPacket.PosRot(
            x, y, z, yaw, pitch, onGround));
    }

    public void sendBlockAction(int action, int x, int y, int z, int face) {
        ServerboundPlayerActionPacket.Action javaAction = switch (action) {
            case 0 -> ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK;
            case 1 -> ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK;
            case 2 -> ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK;
            case 3 -> ServerboundPlayerActionPacket.Action.DROP_ITEM;
            case 4 -> ServerboundPlayerActionPacket.Action.DROP_ALL_ITEMS;
            case 5 -> ServerboundPlayerActionPacket.Action.RELEASE_USE_ITEM;
            case 6 -> ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND;
            default -> ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK;
        };
        sendPacket(new ServerboundPlayerActionPacket(
            javaAction, BlockPos.containing(x, y, z), Direction.from3DDataValue(face)));
    }

    public void sendInventory(int containerId, int slot, int button, int stateId) {
        sendPacket(new ServerboundContainerClickPacket(
            containerId,
            slot,
            button,
            stateId,
            ClickType.PICKUP,
            ItemStack.EMPTY,
            it.unimi.dsi.fastutil.ints.Int2ObjectMaps.emptyMap()
        ));
    }

    public void sendChat(String message) {
        sendPacket(new ServerboundChatPacket(
            message,
            Instant.now(),
            0,
            new MessageSignature(new byte[MessageSignature.BYTES]),
            new LastSeenMessages.Update(0, new BitSet())
        ));
    }

    public void sendCommand(String command) {
        sendPacket(new ServerboundChatCommandPacket(command));
    }

    public void sendChunkRadius(int radius) {
        ClientInformation information = new ClientInformation(
            "en_us",
            Math.max(2, Math.min(radius, 32)),
            ChatVisiblity.FULL,
            true,
            0,
            HumanoidArm.RIGHT,
            false,
            true
        );
        sendPacket(new ServerboundClientInformationPacket(information));
    }

    public void sendInteract(int entityId, boolean attack) {
        if (server == null) {
            return;
        }
        net.minecraft.world.entity.Entity entity = server.overworld().getEntity(entityId);
        if (entity == null) {
            return;
        }
        sendPacket(attack
            ? ServerboundInteractPacket.createAttackPacket(entity, false)
            : ServerboundInteractPacket.createInteractionPacket(
                entity, false, InteractionHand.MAIN_HAND));
    }

    public void sendAnimate() {
        sendPacket(new ServerboundSwingPacket(InteractionHand.MAIN_HAND));
    }

    public void sendHotbar(int slot) {
        sendPacket(new ServerboundSetCarriedItemPacket(slot));
    }

    @SuppressWarnings("deprecation")
    public void sendAbility(boolean flying) {
        Abilities abilities = new Abilities();
        abilities.flying = flying;
        abilities.mayfly = flying;
        sendPacket(new ServerboundPlayerAbilitiesPacket(abilities));
    }

    public void sendLatency(long timestamp) {
        sendPacket(new ServerboundKeepAlivePacket(timestamp));
    }

    public void sendForm(String formId, String response) {
        sendCustomPayload("xbt:form", (formId + ":" + response).getBytes(StandardCharsets.UTF_8));
    }

    public void sendCustomPayload(String channel, byte[] payload) {
        ResourceLocation id = ResourceLocation.parse(channel);
        sendPacket(new ServerboundCustomPayloadPacket(new RawCustomPayload(id, payload)));
    }

    public boolean isConnected() {
        Connection active = connection;
        return connected.get() && active != null && active.isConnected();
    }

    @Override
    public void close() {
        connected.set(false);
        Connection active = connection;
        connection = null;
        if (active != null) {
            active.disconnect(net.minecraft.network.chat.Component.literal("XBT session closed"));
        }
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive()) {
            return null;
        }
        if (type == boolean.class) {
            return false;
        }
        if (type == byte.class) {
            return (byte) 0;
        }
        if (type == short.class) {
            return (short) 0;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == float.class) {
            return 0f;
        }
        if (type == double.class) {
            return 0d;
        }
        if (type == char.class) {
            return '\0';
        }
        return null;
    }

    private record RawCustomPayload(ResourceLocation id, byte[] data)
        implements net.minecraft.network.protocol.common.custom.CustomPacketPayload {
        @Override
        public Type<? extends CustomPacketPayload> type() {
            return new Type<>(id);
        }
    }
}
