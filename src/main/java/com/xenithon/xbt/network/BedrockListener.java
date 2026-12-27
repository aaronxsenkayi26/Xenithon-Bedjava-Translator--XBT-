package com.xenithon.xbt.network;

import com.xenithon.xbt.config.XBTConfig;
import com.xenithon.xbt.session.PlayerSession;
import com.xenithon.xbt.translator.BedrockPacketFactory;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioDatagramChannel;
import org.cloudburstmc.netty.channel.raknet.RakChannelFactory;
import org.cloudburstmc.netty.channel.raknet.config.RakChannelOption;
import org.cloudburstmc.protocol.bedrock.BedrockPong;
import org.cloudburstmc.protocol.bedrock.BedrockServerSession;
import org.cloudburstmc.protocol.bedrock.codec.v748.Bedrock_v748;
import org.cloudburstmc.protocol.bedrock.data.PacketCompressionAlgorithm;
import org.cloudburstmc.protocol.bedrock.netty.initializer.BedrockServerInitializer;
import org.cloudburstmc.protocol.bedrock.packet.AnimatePacket;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacketHandler;
import org.cloudburstmc.protocol.bedrock.packet.CommandRequestPacket;
import org.cloudburstmc.protocol.bedrock.packet.ContainerClosePacket;
import org.cloudburstmc.protocol.bedrock.packet.InteractPacket;
import org.cloudburstmc.protocol.bedrock.packet.InventoryTransactionPacket;
import org.cloudburstmc.protocol.bedrock.packet.LoginPacket;
import org.cloudburstmc.protocol.bedrock.packet.ModalFormResponsePacket;
import org.cloudburstmc.protocol.bedrock.packet.MovePlayerPacket;
import org.cloudburstmc.protocol.bedrock.packet.NetworkSettingsPacket;
import org.cloudburstmc.protocol.bedrock.packet.NetworkStackLatencyPacket;
import org.cloudburstmc.protocol.bedrock.packet.PlayerActionPacket;
import org.cloudburstmc.protocol.bedrock.packet.PlayerAuthInputPacket;
import org.cloudburstmc.protocol.bedrock.packet.PlayerHotbarPacket;
import org.cloudburstmc.protocol.bedrock.packet.PlayStatusPacket;
import org.cloudburstmc.protocol.bedrock.packet.RequestChunkRadiusPacket;
import org.cloudburstmc.protocol.bedrock.packet.RequestNetworkSettingsPacket;
import org.cloudburstmc.protocol.bedrock.packet.ResourcePackChunkRequestPacket;
import org.cloudburstmc.protocol.bedrock.packet.ResourcePackClientResponsePacket;
import org.cloudburstmc.protocol.bedrock.packet.SetLocalPlayerAsInitializedPacket;
import org.cloudburstmc.protocol.bedrock.packet.TextPacket;
import org.cloudburstmc.protocol.common.PacketSignal;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

public final class BedrockListener implements AutoCloseable {
    private static final long SERVER_GUID = 0x584254434f4e4e45L;

    private final XBTConfig config;
    private final Consumer<PlayerSession> clientHandler;
    private final Map<String, PlayerSession> sessions = new ConcurrentHashMap<>();
    private final AtomicBoolean running = new AtomicBoolean();
    private volatile Channel serverChannel;
    private volatile NioEventLoopGroup eventLoopGroup;

    public BedrockListener(XBTConfig config, Consumer<PlayerSession> clientHandler) {
        this.config = config;
        this.clientHandler = clientHandler;
    }

    public void start() throws IOException {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        NioEventLoopGroup group = new NioEventLoopGroup();
        eventLoopGroup = group;
        BedrockPong pong = new BedrockPong()
            .edition("MCPE")
            .motd(config.motd())
            .protocolVersion(Bedrock_v748.CODEC.getProtocolVersion())
            .version("1.21.1")
            .playerCount(0)
            .maximumPlayerCount(config.maxPlayers())
            .serverId(SERVER_GUID)
            .subMotd("XBT")
            .gameType("Survival")
            .nintendoLimited(false)
            .ipv4Port(config.bedrockPort())
            .ipv6Port(config.bedrockPort());

        ServerBootstrap bootstrap = new ServerBootstrap()
            .channelFactory(RakChannelFactory.server(NioDatagramChannel.class))
            .option(RakChannelOption.RAK_ADVERTISEMENT, pong.toByteBuf())
            .option(RakChannelOption.RAK_GUID, SERVER_GUID)
            .option(RakChannelOption.RAK_MAX_CONNECTIONS, config.maxPlayers())
            .group(group)
            .childHandler(new BedrockServerInitializer() {
                @Override
                protected void initSession(BedrockServerSession session) {
                    session.setCodec(Bedrock_v748.CODEC);
                    session.setPacketHandler(new XbtPacketHandler(session));
                }
            });

        serverChannel = bootstrap.bind(new InetSocketAddress(config.bedrockPort()))
            .syncUninterruptibly()
            .channel();
    }

    private final class XbtPacketHandler implements BedrockPacketHandler {
        private final BedrockServerSession bedrockSession;

        private XbtPacketHandler(BedrockServerSession bedrockSession) {
            this.bedrockSession = bedrockSession;
        }

        @Override
        public PacketSignal handle(RequestNetworkSettingsPacket packet) {
            bedrockSession.setCompression(PacketCompressionAlgorithm.ZLIB);
            NetworkSettingsPacket settings = new NetworkSettingsPacket();
            settings.setCompressionThreshold(256);
            settings.setCompressionAlgorithm(PacketCompressionAlgorithm.ZLIB);
            settings.setClientThrottleEnabled(false);
            settings.setClientThrottleThreshold(0);
            settings.setClientThrottleScalar(0f);
            bedrockSession.sendPacket(settings);
            return PacketSignal.HANDLED;
        }

        @Override
        public PacketSignal handle(LoginPacket packet) {
            try {
                AuthHandler.LoginProfile profile = AuthHandler.authenticate(packet);
                PlayerSession session = getOrCreate(bedrockSession);
                session.setAuthProfile(profile);
                if (session.attachBedrock(bedrockSession)) {
                    clientHandler.accept(session);
                }
                PlayStatusPacket status = new PlayStatusPacket();
                status.setStatus(PlayStatusPacket.Status.LOGIN_SUCCESS);
                bedrockSession.sendPacket(status);
                bedrockSession.sendPacket(BedrockPacketFactory.resourcePacksInfo());
                return PacketSignal.HANDLED;
            } catch (Exception exception) {
                bedrockSession.disconnect("XBT authentication failed", false);
                return PacketSignal.HANDLED;
            }
        }

        @Override
        public PacketSignal handle(ResourcePackClientResponsePacket packet) {
            switch (packet.getStatus()) {
                case REFUSED -> bedrockSession.disconnect("Required resource packs were refused", false);
                case HAVE_ALL_PACKS -> bedrockSession.sendPacket(BedrockPacketFactory.resourcePackStack());
                case COMPLETED -> {
                    PlayStatusPacket status = new PlayStatusPacket();
                    status.setStatus(PlayStatusPacket.Status.PLAYER_SPAWN);
                    bedrockSession.sendPacket(status);
                }
                default -> {
                }
            }
            return PacketSignal.HANDLED;
        }

        @Override
        public PacketSignal handle(ResourcePackChunkRequestPacket packet) {
            return PacketSignal.HANDLED;
        }

        @Override
        public PacketSignal handle(MovePlayerPacket packet) {
            PlayerSession session = getOrCreate(bedrockSession);
            session.handleMovement(
                packet.getPosition().getX(),
                packet.getPosition().getY(),
                packet.getPosition().getZ(),
                packet.getRotation().getY(),
                packet.getRotation().getX(),
                packet.isOnGround()
            );
            return PacketSignal.HANDLED;
        }

        @Override
        public PacketSignal handle(PlayerAuthInputPacket packet) {
            PlayerSession session = getOrCreate(bedrockSession);
            session.handleMovement(
                packet.getPosition().getX(),
                packet.getPosition().getY(),
                packet.getPosition().getZ(),
                packet.getRotation().getY(),
                packet.getRotation().getX(),
                false
            );
            return PacketSignal.HANDLED;
        }

        @Override
        public PacketSignal handle(PlayerActionPacket packet) {
            PlayerSession session = getOrCreate(bedrockSession);
            session.handleBlockAction(
                packet.getAction().ordinal(),
                packet.getBlockPosition().getX(),
                packet.getBlockPosition().getY(),
                packet.getBlockPosition().getZ(),
                packet.getFace()
            );
            return PacketSignal.HANDLED;
        }

        @Override
        public PacketSignal handle(InventoryTransactionPacket packet) {
            PlayerSession session = getOrCreate(bedrockSession);
            session.handleInventory(
                packet.getHotbarSlot(),
                packet.getHotbarSlot(),
                packet.getActionType(),
                0
            );
            return PacketSignal.HANDLED;
        }

        @Override
        public PacketSignal handle(TextPacket packet) {
            PlayerSession session = getOrCreate(bedrockSession);
            session.handleChat(packet.getMessage());
            return PacketSignal.HANDLED;
        }

        @Override
        public PacketSignal handle(CommandRequestPacket packet) {
            PlayerSession session = getOrCreate(bedrockSession);
            session.handleCommand(packet.getCommand());
            return PacketSignal.HANDLED;
        }

        @Override
        public PacketSignal handle(ModalFormResponsePacket packet) {
            PlayerSession session = getOrCreate(bedrockSession);
            session.handleForm(String.valueOf(packet.getFormId()), packet.getFormData());
            return PacketSignal.HANDLED;
        }

        @Override
        public PacketSignal handle(RequestChunkRadiusPacket packet) {
            PlayerSession session = getOrCreate(bedrockSession);
            session.handleChunkRadius(packet.getRadius());
            return PacketSignal.HANDLED;
        }

        @Override
        public PacketSignal handle(NetworkStackLatencyPacket packet) {
            PlayerSession session = getOrCreate(bedrockSession);
            session.handleLatency(packet.getTimestamp());
            return PacketSignal.HANDLED;
        }

        @Override
        public PacketSignal handle(InteractPacket packet) {
            PlayerSession session = getOrCreate(bedrockSession);
            session.handleInteract((int) packet.getRuntimeEntityId(),
                packet.getAction() == InteractPacket.Action.DAMAGE);
            return PacketSignal.HANDLED;
        }

        @Override
        public PacketSignal handle(AnimatePacket packet) {
            PlayerSession session = getOrCreate(bedrockSession);
            session.handleAnimate();
            return PacketSignal.HANDLED;
        }

        @Override
        public PacketSignal handle(PlayerHotbarPacket packet) {
            PlayerSession session = getOrCreate(bedrockSession);
            session.handleHotbar(packet.getSelectedHotbarSlot());
            return PacketSignal.HANDLED;
        }

        @Override
        public PacketSignal handle(SetLocalPlayerAsInitializedPacket packet) {
            PlayerSession session = getOrCreate(bedrockSession);
            session.handleAbility(false);
            return PacketSignal.HANDLED;
        }

        @Override
        public PacketSignal handle(ContainerClosePacket packet) {
            return PacketSignal.HANDLED;
        }

        @Override
        public void onDisconnect(CharSequence reason) {
            InetSocketAddress remote = remoteAddress(bedrockSession);
            if (remote != null) {
                PlayerSession session = sessions.remove(key(remote));
                if (session != null) {
                    session.close();
                }
            }
        }
    }

    private PlayerSession getOrCreate(BedrockServerSession bedrockSession) {
        InetSocketAddress remote = remoteAddress(bedrockSession);
        if (remote == null) {
            throw new IllegalStateException("Bedrock session has no remote address");
        }
        return sessions.computeIfAbsent(key(remote),
            ignored -> new PlayerSession(remote.getAddress(), remote.getPort()));
    }

    private static InetSocketAddress remoteAddress(BedrockServerSession session) {
        if (session.getPeer().getSocketAddress() instanceof InetSocketAddress address) {
            return address;
        }
        return null;
    }

    private static String key(InetSocketAddress address) {
        return address.getAddress().getHostAddress() + ":" + address.getPort();
    }

    public void stop() {
        running.set(false);
        Channel channel = serverChannel;
        serverChannel = null;
        if (channel != null) {
            channel.close().syncUninterruptibly();
        }
        NioEventLoopGroup group = eventLoopGroup;
        eventLoopGroup = null;
        if (group != null) {
            group.shutdownGracefully().syncUninterruptibly();
        }
        sessions.values().forEach(PlayerSession::close);
        sessions.clear();
    }

    public int sessionCount() {
        return sessions.size();
    }

    @Override
    public void close() {
        stop();
    }
}
